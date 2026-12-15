// Windows Installer bridge for upgrades from packages that recursively remove INSTALLDIR.
// Never logs file contents. Backups remain outside INSTALLDIR for recovery after failed upgrades.
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <msiquery.h>
#include <bcrypt.h>
#include <shlobj.h>
#include <filesystem>
#include <fstream>
#include <map>
#include <set>
#include <string>
#include <vector>
#include <stdexcept>
#include <algorithm>
#include <cwctype>
#include <sstream>

namespace fs = std::filesystem;
using Hash = std::vector<unsigned char>;
struct Handle {
    HANDLE value;
    ~Handle() { if (value != INVALID_HANDLE_VALUE) CloseHandle(value); }
};
struct MsiHandle {
    MSIHANDLE value = 0;
    ~MsiHandle() { if (value) MsiCloseHandle(value); }
};
static void require(bool ok) { if (!ok) throw std::runtime_error("User data preservation failed"); }
static std::wstring property(MSIHANDLE session, const wchar_t* name) {
    DWORD size = 0; wchar_t empty = 0;
    MsiGetPropertyW(session, name, &empty, &size);
    std::wstring result(size + 1, 0);
    ++size;
    require(MsiGetPropertyW(session, name, result.data(), &size) == ERROR_SUCCESS);
    result.resize(size); return result;
}
static std::wstring field(MSIHANDLE record, UINT index) {
    DWORD size = 0; wchar_t empty = 0;
    MsiRecordGetStringW(record, index, &empty, &size);
    std::wstring result(size + 1, 0); ++size;
    require(MsiRecordGetStringW(record, index, result.data(), &size) == ERROR_SUCCESS);
    result.resize(size); return result;
}
static std::wstring key(const fs::path& path) {
    auto result = fs::absolute(path).lexically_normal().wstring();
    std::transform(result.begin(), result.end(), result.begin(), towlower);
    while (result.size() > 3 && result.back() == L'\\') result.pop_back();
    return result;
}
static void noReparse(const fs::path& path) {
    fs::path current;
    for (const auto& part : fs::absolute(path)) {
        current /= part;
        auto attributes = GetFileAttributesW(current.c_str());
        require(attributes == INVALID_FILE_ATTRIBUTES || !(attributes & FILE_ATTRIBUTE_REPARSE_POINT));
    }
}
static bool within(const fs::path& path, const fs::path& parent) {
    auto child = key(path); auto ancestor = key(parent);
    return child == ancestor || child.compare(0, ancestor.size() + 1, ancestor + L"\\") == 0;
}
static fs::path root(const std::wstring& value) {
    fs::path result = fs::path(value).lexically_normal();
    require(result.is_absolute() && result != result.root_path());
    noReparse(result); return result;
}
static Hash hashFile(const fs::path& path) {
    noReparse(path);
    Handle file{CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING,
                           FILE_FLAG_OPEN_REPARSE_POINT, nullptr)};
    require(file.value != INVALID_HANDLE_VALUE);
    BCRYPT_ALG_HANDLE algorithm = nullptr; BCRYPT_HASH_HANDLE hash = nullptr;
    require(BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_SHA256_ALGORITHM, nullptr, 0) == 0);
    Hash result(32); std::vector<unsigned char> buffer(65536);
    try {
        require(BCryptCreateHash(algorithm, &hash, nullptr, 0, nullptr, 0, 0) == 0);
        DWORD read = 0;
        do {
            require(ReadFile(file.value, buffer.data(), static_cast<DWORD>(buffer.size()), &read, nullptr) != 0);
            if (read) require(BCryptHashData(hash, buffer.data(), read, 0) == 0);
        } while (read);
        require(BCryptFinishHash(hash, result.data(), 32, 0) == 0);
    } catch (...) {
        if (hash) BCryptDestroyHash(hash);
        BCryptCloseAlgorithmProvider(algorithm, 0); throw;
    }
    BCryptDestroyHash(hash); BCryptCloseAlgorithmProvider(algorithm, 0); return result;
}
static std::wstring hex(const Hash& hash) {
    const wchar_t* digits = L"0123456789abcdef"; std::wstring result;
    for (auto byte : hash) { result += digits[byte >> 4]; result += digits[byte & 15]; }
    return result;
}
static Hash hashBytes(const std::string& bytes) {
    BCRYPT_ALG_HANDLE algorithm = nullptr; BCRYPT_HASH_HANDLE hash = nullptr; Hash result(32);
    require(bytes.size() <= MAXDWORD);
    require(BCryptOpenAlgorithmProvider(&algorithm, BCRYPT_SHA256_ALGORITHM, nullptr, 0) == 0);
    try {
        require(BCryptCreateHash(algorithm, &hash, nullptr, 0, nullptr, 0, 0) == 0);
        require(BCryptHashData(hash, reinterpret_cast<PUCHAR>(const_cast<char*>(bytes.data())), static_cast<ULONG>(bytes.size()), 0) == 0);
        require(BCryptFinishHash(hash, result.data(), 32, 0) == 0);
    } catch (...) {
        if (hash) BCryptDestroyHash(hash);
        BCryptCloseAlgorithmProvider(algorithm, 0); throw;
    }
    BCryptDestroyHash(hash); BCryptCloseAlgorithmProvider(algorithm, 0); return result;
}
static std::set<std::wstring> managedFiles(MSIHANDLE database, const std::wstring& product,
                                         MSIHANDLE session = 0) {
    struct Component { std::wstring guid, directory; };
    std::map<std::wstring, Component> components;
    MsiHandle view;
    require(MsiDatabaseOpenViewW(database, L"SELECT `Component`, `ComponentId`, `Directory_` FROM `Component`", &view.value) == ERROR_SUCCESS);
    require(MsiViewExecute(view.value, 0) == ERROR_SUCCESS);
    MSIHANDLE row = 0;
    while (MsiViewFetch(view.value, &row) == ERROR_SUCCESS) {
        MsiHandle record{row}; components[field(row, 1)] = {field(row, 2), field(row, 3)};
    }
    MsiHandle files;
    require(MsiDatabaseOpenViewW(database, L"SELECT `Component_`, `FileName` FROM `File`", &files.value) == ERROR_SUCCESS);
    require(MsiViewExecute(files.value, 0) == ERROR_SUCCESS);
    std::set<std::wstring> result;
    while (MsiViewFetch(files.value, &row) == ERROR_SUCCESS) {
        MsiHandle record{row}; const auto& component = components.at(field(row, 1));
        std::wstring path(32768, 0); DWORD size = static_cast<DWORD>(path.size());
        if (session) {
            require(MsiGetTargetPathW(session, component.directory.c_str(), path.data(), &size) == ERROR_SUCCESS);
            path.resize(size); auto name = field(row, 2); auto divider = name.find(L'|');
            if (divider != std::wstring::npos) name = name.substr(divider + 1);
            result.insert(key(fs::path(path) / name));
        } else {
            // jpackage gives every packaged file its own component/key file.
            auto state = MsiGetComponentPathW(product.c_str(), component.guid.c_str(), path.data(), &size);
            require(state == INSTALLSTATE_LOCAL); path.resize(size); result.insert(key(path));
        }
    }
    return result;
}
static void message(MSIHANDLE session, const wchar_t* text) {
    MsiHandle record{MsiCreateRecord(0)}; MsiRecordSetStringW(record.value, 0, text);
    MsiProcessMessage(session, INSTALLMESSAGE_INFO, record.value);
}
static UINT failure(MSIHANDLE session) {
    message(session, L"Counselor could not safely preserve player files. Installation stopped; any completed backup is retained under LocalAppData/Clash of Legends/Counselor/Upgrade backups.");
    return ERROR_INSTALL_FAILURE;
}

extern "C" __declspec(dllexport) UINT __stdcall BackupUserData(MSIHANDLE session) {
    try {
        auto product = property(session, L"JP_UPGRADABLE_FOUND");
        require(!product.empty() && product.find(L';') == std::wstring::npos);
        auto previous = root(property(session, L"COUNSELOR_PREVIOUS_DIR"));
        auto target = root(property(session, L"INSTALLDIR"));
        DWORD size = 32768; std::wstring package(size, 0);
        require(MsiGetProductInfoW(product.c_str(), INSTALLPROPERTY_LOCALPACKAGE, package.data(), &size) == ERROR_SUCCESS);
        package.resize(size); MsiHandle oldDatabase;
        require(MsiOpenDatabaseW(package.c_str(), MSIDBOPEN_READONLY, &oldDatabase.value) == ERROR_SUCCESS);
        auto oldManaged = managedFiles(oldDatabase.value, product);
        MsiHandle database{MsiGetActiveDatabase(session)};
        auto newManaged = managedFiles(database.value, L"", session);
        PWSTR local = nullptr; require(SUCCEEDED(SHGetKnownFolderPath(FOLDERID_LocalAppData, 0, nullptr, &local)));
        fs::path base(local); CoTaskMemFree(local);
        GUID id; require(SUCCEEDED(CoCreateGuid(&id))); wchar_t uuid[40]; StringFromGUID2(id, uuid, 40);
        auto backup = base / L"Clash of Legends" / L"Counselor" / L"Upgrade backups" / uuid;
        require(!within(backup, previous) && !within(backup, target));
        noReparse(backup); require(fs::create_directories(backup / L"files"));
        std::ostringstream manifest;
        for (const auto& entry : fs::recursive_directory_iterator(previous)) {
            noReparse(entry.path());
            if (!entry.is_regular_file() || oldManaged.count(key(entry.path()))) continue;
            auto relative = entry.path().lexically_relative(previous);
            require(!newManaged.count(key(target / relative))); // Never overwrite a new application file.
            auto destination = backup / L"files" / relative;
            fs::create_directories(destination.parent_path());
            require(CopyFileW(entry.path().c_str(), destination.c_str(), TRUE) != 0);
            auto digest = hashFile(destination); require(digest == hashFile(entry.path()));
            auto name = relative.wstring(); auto length = static_cast<DWORD>(name.size());
            manifest.write(reinterpret_cast<const char*>(&length), sizeof(length));
            manifest.write(reinterpret_cast<const char*>(name.data()), length * sizeof(wchar_t));
            manifest.write(reinterpret_cast<const char*>(digest.data()), 32); require(manifest.good());
        }
        // Authenticate the in-memory inventory, never a user-writable manifest read back from disk.
        auto bytes = manifest.str(); auto manifestHash = hashBytes(bytes);
        std::ofstream savedManifest(backup / L"manifest", std::ios::binary);
        savedManifest.write(bytes.data(), static_cast<std::streamsize>(bytes.size()));
        savedManifest.close(); require(savedManifest.good() && hashFile(backup / L"manifest") == manifestHash);
        auto prefix = backup.wstring() + L"|" + hex(manifestHash) + L"|";
        require(MsiSetPropertyW(session, L"CounselorRestoreUserData", (prefix + target.wstring()).c_str()) == ERROR_SUCCESS);
        require(MsiSetPropertyW(session, L"CounselorRollbackUserData", (prefix + previous.wstring()).c_str()) == ERROR_SUCCESS);
        message(session, L"Counselor user-file backup completed and verified; backup retained for recovery.");
        return ERROR_SUCCESS;
    } catch (...) { return failure(session); }
}

extern "C" __declspec(dllexport) UINT __stdcall RestoreUserData(MSIHANDLE session) {
    try {
        auto data = property(session, L"CustomActionData"); auto first = data.find(L'|'); auto last = data.find(L'|', first + 1);
        require(first != std::wstring::npos && last != std::wstring::npos);
        auto backup = root(data.substr(0, first)); auto target = root(data.substr(last + 1));
        // Hold the validated manifest open without write/delete sharing while using its records.
        Handle locked{CreateFileW((backup / L"manifest").c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, 0, nullptr)};
        require(locked.value != INVALID_HANDLE_VALUE);
        require(hex(hashFile(backup / L"manifest")) == data.substr(first + 1, last - first - 1));
        std::ifstream manifest(backup / L"manifest", std::ios::binary);
        for (;;) {
            DWORD length = 0; manifest.read(reinterpret_cast<char*>(&length), sizeof(length));
            if (manifest.eof() && manifest.gcount() == 0) break;
            require(manifest.good() && length > 0 && length < 32768);
            std::wstring name(length, 0); Hash digest(32);
            manifest.read(reinterpret_cast<char*>(name.data()), length * sizeof(wchar_t));
            manifest.read(reinterpret_cast<char*>(digest.data()), 32); require(manifest.good());
            fs::path relative(name); require(!relative.is_absolute());
            for (const auto& part : relative) require(part != L".." && part != L".");
            auto source = backup / L"files" / relative; auto destination = target / relative;
            noReparse(source); noReparse(destination);
            Handle sourceLock{CreateFileW(source.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, FILE_FLAG_OPEN_REPARSE_POINT, nullptr)};
            require(sourceLock.value != INVALID_HANDLE_VALUE && hashFile(source) == digest);
            fs::create_directories(destination.parent_path()); noReparse(destination);
            if (fs::exists(destination)) require(hashFile(destination) == digest);
            else require(CopyFileW(source.c_str(), destination.c_str(), TRUE) != 0);
            require(hashFile(destination) == digest);
        }
        message(session, L"Counselor player files restored and verified."); return ERROR_SUCCESS;
    } catch (...) { return failure(session); }
}

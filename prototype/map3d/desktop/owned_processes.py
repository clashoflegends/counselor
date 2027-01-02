"""Track and clean up only the Windows helper processes owned by a test JVM."""
import ctypes
from ctypes import wintypes as W


class ProcessEntry(ctypes.Structure):
    _fields_ = [('size', W.DWORD), ('usage', W.DWORD), ('pid', W.DWORD), ('heap', ctypes.c_size_t),
                ('module', W.DWORD), ('threads', W.DWORD), ('parent', W.DWORD),
                ('priority', W.LONG), ('flags', W.DWORD), ('name', W.WCHAR * 260)]


class MemoryCounters(ctypes.Structure):
    _fields_ = [('size', W.DWORD), ('faults', W.DWORD)] + [
        (name, ctypes.c_size_t) for name in ['peak', 'rss', 'peak_paged', 'paged', 'peak_nonpaged',
                                           'nonpaged', 'pagefile', 'peak_pagefile']]


class OwnedProcesses:
    """Read only descendants of this test's JVM. Never inspect command lines or unrelated memory."""
    def __init__(self, pid):
        self.pid = pid
        self.seen = {pid}
        self.handles = {}
        self.kernel = ctypes.WinDLL('kernel32', use_last_error=True)
        self.psapi = ctypes.WinDLL('psapi', use_last_error=True)
        self.kernel.CreateToolhelp32Snapshot.argtypes = [W.DWORD, W.DWORD]
        self.kernel.CreateToolhelp32Snapshot.restype = W.HANDLE
        self.kernel.Process32FirstW.argtypes = [W.HANDLE, ctypes.POINTER(ProcessEntry)]
        self.kernel.Process32NextW.argtypes = [W.HANDLE, ctypes.POINTER(ProcessEntry)]
        self.kernel.OpenProcess.argtypes = [W.DWORD, W.BOOL, W.DWORD]
        self.kernel.OpenProcess.restype = W.HANDLE
        self.kernel.CloseHandle.argtypes = [W.HANDLE]
        self.kernel.GetExitCodeProcess.argtypes = [W.HANDLE, ctypes.POINTER(W.DWORD)]
        self.kernel.TerminateProcess.argtypes = [W.HANDLE, W.UINT]
        self.kernel.WaitForSingleObject.argtypes = [W.HANDLE, W.DWORD]
        self.psapi.GetProcessMemoryInfo.argtypes = [W.HANDLE, ctypes.POINTER(MemoryCounters), W.DWORD]

    def sample(self):
        snapshot = self.kernel.CreateToolhelp32Snapshot(2, 0)
        if snapshot == ctypes.c_void_p(-1).value:
            raise OSError('Cannot enumerate probe descendants')
        entries = {}
        try:
            item = ProcessEntry()
            item.size = ctypes.sizeof(item)
            found = self.kernel.Process32FirstW(snapshot, ctypes.byref(item))
            while found:
                entries[item.pid] = (item.parent, item.name)
                found = self.kernel.Process32NextW(snapshot, ctypes.byref(item))
        finally:
            self.kernel.CloseHandle(snapshot)
        owned = {self.pid}
        while True:
            expanded = owned | {pid for pid, (parent, _) in entries.items() if parent in owned}
            if expanded == owned:
                break
            owned = expanded
        # Keep only recorded descendants, and only this JVM or its expected CEF helper image.
        owned |= {pid for pid, handle in self.handles.items() if self.running(handle)}
        self.seen |= owned
        total, unreadable, active = 0, 0, []
        for pid in owned & entries.keys():
            handle = self.handles.get(pid)
            if handle is None:
                # Retain exact owned process objects, preventing PID-reuse mistakes during cleanup.
                handle = self.kernel.OpenProcess(0x100411, False, pid)
                if handle:
                    self.handles[pid] = handle
            if not handle:
                unreadable += 1
                continue
            info = MemoryCounters()
            info.size = ctypes.sizeof(info)
            if self.psapi.GetProcessMemoryInfo(handle, ctypes.byref(info), info.size):
                total += info.rss
                active.append(pid)
            else:
                unreadable += 1
        return {'rssBytes': total, 'processes': len(active), 'unreadable': unreadable,
                'remainingHelpers': sum(pid != self.pid for pid in active)}

    def running(self, handle):
        code = W.DWORD()
        return bool(self.kernel.GetExitCodeProcess(handle, ctypes.byref(code))) and code.value == 259

    def close(self):
        failures = forced = 0
        objects = len(self.handles)
        for pid, handle in self.handles.items():
            try:
                if self.running(handle):
                    forced += 1
                    if not self.kernel.TerminateProcess(handle, 1):
                        failures += 1
                    else:
                        self.kernel.WaitForSingleObject(handle, 5000)
                        failures += int(self.running(handle))
            finally:
                self.kernel.CloseHandle(handle)
        self.handles.clear()
        return {'failures': failures, 'forcedTerminations': forced, 'ownedObjectsReleased': objects}


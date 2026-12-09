package control;

import business.BusinessException;
import control.facade.WorldFacadeCounselor;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.log4j.AppenderSkeleton;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;
import org.apache.log4j.spi.LoggingEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistenceCommons.MissingFileException;
import static org.junit.jupiter.api.Assertions.*;

class ResultsFileFailureTest {
    @TempDir Path folder;

    private static class Failures extends AppenderSkeleton {
        final List<LoggingEvent> events = new ArrayList<>();
        @Override protected void append(LoggingEvent event) {
            if (event.getLevel().isGreaterOrEqual(Level.WARN)) events.add(event);
        }
        @Override public void close() { }
        @Override public boolean requiresLayout() { return false; }
    }

    @Test void missingGzipAtStartupLogsOnceWithoutStackTrace() {
        missingFile("absent.rr.egf", true);
    }

    @Test void missingXmlOpenedManuallyLogsOnceWithoutStackTrace() {
        missingFile("absent.xml", false);
    }

    private void missingFile(String name, boolean startup) {
        File file = folder.resolve(name).toFile();
        Failures failures = new Failures();
        Logger root = Logger.getRootLogger();
        root.addAppender(failures);
        try {
            BusinessException failure = assertThrows(BusinessException.class,
                    () -> WorldFacadeCounselor.getInstance().doStart(file));
            assertInstanceOf(MissingFileException.class, failure.getCause());
            assertTrue(failures.events.isEmpty(), "lower layers must not log an expected missing file");
            WorldControler.logResultsOpenFailure(file, startup, failure);
            assertEquals(1, failures.events.size());
            LoggingEvent event = failures.events.get(0);
            assertEquals(Level.WARN, event.getLevel());
            assertNull(event.getThrowableInformation());
            assertTrue(event.getRenderedMessage().contains(startup ? "autoload" : "open"));
            assertTrue(event.getRenderedMessage().contains(file.getAbsolutePath()));
        } finally {
            root.removeAppender(failures);
        }
    }

    @Test void corruptExistingFileRetainsErrorDiagnostics() throws Exception {
        File file = Files.writeString(folder.resolve("corrupt.rr.egf"), "not gzip").toFile();
        Failures failures = new Failures();
        Logger root = Logger.getRootLogger();
        root.addAppender(failures);
        try {
            BusinessException failure = assertThrows(BusinessException.class,
                    () -> WorldFacadeCounselor.getInstance().doStart(file));
            assertFalse(failure.getCause() instanceof MissingFileException);
            failures.events.clear();
            WorldControler.logResultsOpenFailure(file, true, failure);
            assertEquals(1, failures.events.size());
            assertEquals(Level.ERROR, failures.events.get(0).getLevel());
            assertNotNull(failures.events.get(0).getThrowableInformation());
        } finally {
            root.removeAppender(failures);
        }
        assertTrue(Files.deleteIfExists(file.toPath()), "a failed gzip open must release its file handle");
    }

    @Test void invalidPathRemainsAHandledPersistenceFailure() {
        File file = new File("bad" + (char) 0 + "name.xml");
        BusinessException failure = assertThrows(BusinessException.class,
                () -> WorldFacadeCounselor.getInstance().doStart(file));
        assertInstanceOf(persistenceCommons.PersistenceException.class, failure.getCause());
        assertFalse(failure.getCause() instanceof MissingFileException);
        assertInstanceOf(java.io.FileNotFoundException.class, failure.getCause().getCause());
        assertThrows(persistenceCommons.PersistenceException.class,
                () -> persistenceCommons.ZipManager.getInstance().doUncompressGzip(file));
    }
}

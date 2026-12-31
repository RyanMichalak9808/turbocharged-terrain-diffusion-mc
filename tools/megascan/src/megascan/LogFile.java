package megascan;

import org.slf4j.ILoggerFactory;
import org.slf4j.IMarkerFactory;
import org.slf4j.Logger;
import org.slf4j.Marker;
import org.slf4j.event.Level;
import org.slf4j.helpers.BasicMarkerFactory;
import org.slf4j.helpers.LegacyAbstractLogger;
import org.slf4j.helpers.MessageFormatter;
import org.slf4j.helpers.NOPMDCAdapter;
import org.slf4j.spi.MDCAdapter;
import org.slf4j.spi.SLF4JServiceProvider;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;

/** Sends the mod's log to scan-log.txt; errors, and what the AI models are doing, also show in the window. */
public final class LogFile implements SLF4JServiceProvider {
    private static PrintWriter out;

    private static synchronized void write(String level, String name, String text, Throwable t) {
        try {
            if (out == null) out = new PrintWriter(Files.newBufferedWriter(Path.of(System.getProperty("megascan.dir", "."), "scan-log.txt")), true);
            out.println(LocalTime.now().withNano(0) + " " + level + " " + name.substring(name.lastIndexOf('.') + 1) + ": " + text);
            if (t != null) t.printStackTrace(out);
        } catch (Exception e) {
            // a log that cannot be written must not stop the scan
        }
        if (level.equals("ERROR") || name.endsWith("ModelAssetManager")) System.out.println("   " + text + (t == null ? "" : " (" + t + ")"));
    }

    private static final class Log extends LegacyAbstractLogger {
        Log(String n) {
            name = n;
        }

        @Override
        protected String getFullyQualifiedCallerName() {
            return null;
        }

        @Override
        protected void handleNormalizedLoggingCall(Level level, Marker marker, String msg, Object[] args, Throwable t) {
            write(level.toString(), name, MessageFormatter.basicArrayFormat(msg, args), t);
        }

        @Override
        public boolean isTraceEnabled() {
            return false;
        }

        @Override
        public boolean isDebugEnabled() {
            return false;
        }

        @Override
        public boolean isInfoEnabled() {
            return true;
        }

        @Override
        public boolean isWarnEnabled() {
            return true;
        }

        @Override
        public boolean isErrorEnabled() {
            return true;
        }
    }

    private final IMarkerFactory markers = new BasicMarkerFactory();
    private final MDCAdapter mdc = new NOPMDCAdapter();

    @Override
    public ILoggerFactory getLoggerFactory() {
        return Log::new;
    }

    @Override
    public IMarkerFactory getMarkerFactory() {
        return markers;
    }

    @Override
    public MDCAdapter getMDCAdapter() {
        return mdc;
    }

    @Override
    public String getRequestedApiVersion() {
        return "2.0.99";
    }

    @Override
    public void initialize() {
    }
}

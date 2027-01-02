package control.services.map3d;

/** Monotonic actor/order/slot revision, including programmatic changes; retains no actors or widgets. */
public final class MapInputContext {
    private static final java.util.concurrent.atomic.AtomicLong REVISION = new java.util.concurrent.atomic.AtomicLong();
    private MapInputContext() { }
    public static void changed() { REVISION.incrementAndGet(); }
    public static long revision() { return REVISION.get(); }
}

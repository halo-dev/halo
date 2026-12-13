package run.halo.app.infra;

/**
 * Phase of system initialization.
 *
 * <p>Values are explicit so inserting a phase does not shift the phases plugins already target.
 *
 * @author johnniang
 */
public enum InitializationPhase {
    FIRST(Integer.MIN_VALUE),

    SCHEME(Integer.MIN_VALUE + 100),

    /** Migrate legacy extension rows into dedicated tables after schemes exist and before resources are reconciled. */
    EXTENSION_STORAGE_MIGRATION(150),

    EXTENSION_RESOURCES(200),

    THEME_ROUTER_FUNCTIONS(300),

    GC_CONTROLLER(400),

    CONTROLLERS(500),

    LAST(Integer.MAX_VALUE),
    ;

    private final int phase;

    InitializationPhase(int phase) {
        this.phase = phase;
    }

    public int getPhase() {
        return phase;
    }
}

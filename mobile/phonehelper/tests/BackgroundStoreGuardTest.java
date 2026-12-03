/** Verifies the physical window policy for background and foreground tasks. */
public final class BackgroundStoreGuardTest {
    public static void main(String[] args) {
        String store = "com.hihonor.appmarket";
        check(store, false, true, false);
        check(store, false, false, true);
        check(store, true, true, true);
        check("com.hihonor.gamecenter", false, true, false);
        check("com.android.packageinstaller", false, true, true);
        check("com.hihonor.android.packageinstaller", false, true, true);
        check("com.android.settings", false, true, false);
        System.out.println("7 physical window decisions passed");
    }

    private static void check(String pkg, boolean foreground, boolean guardDisabled, boolean expected) {
        if (PhoneBatch.blocksPhysicalInstallSurface(pkg, foreground, guardDisabled) != expected) {
            throw new AssertionError(pkg + " foreground=" + foreground + " guardDisabled=" + guardDisabled);
        }
    }
}

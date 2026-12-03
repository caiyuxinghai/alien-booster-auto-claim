import java.lang.reflect.Method;
import java.util.Arrays;

/** On-device regression using the installed Honor packages; no windows are opened. */
public final class HonorQuickAppRecoveryTest {
    private static final String ENGINE = "com.hihonor.quickengine";
    private static final String ENTRY = ".activity.LauncherActivity$Launcher";

    public static void main(String[] args) throws Exception {
        Method recover = DualDaemon.class.getDeclaredMethod("canRecoverFrom",
            PhoneBatch.Outside.class, java.util.List.class, boolean.class);
        recover.setAccessible(true);
        for (int slot = 0; slot <= 2; slot++) {
            check(recover, ENGINE, ENGINE + ENTRY + slot, 0, true, true);
            check(recover, ENGINE, ENTRY + slot, 0, true, true);
            check(recover, ENGINE, ENGINE + ENTRY + slot, 0, false, false);
        }
        check(recover, ENGINE, ENTRY + "3", 0, true, false);
        check(recover, ENGINE, ENTRY + "0", 128, true, false);
        check(recover, "com.android.settings", "com.android.settings.Settings", 0, true, false);
        System.out.println("12 background recovery decisions passed");
    }

    private static void check(Method recover, String pkg, String activity, int user,
                              boolean protectionDisabled, boolean expected) throws Exception {
        boolean result = (boolean) recover.invoke(null, new PhoneBatch.Outside(pkg, activity, user),
            Arrays.asList(0, 128), protectionDisabled);
        if (result != expected) throw new AssertionError(pkg + "/" + activity + " u" + user);
    }
}

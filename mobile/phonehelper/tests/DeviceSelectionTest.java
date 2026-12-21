import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Exercises the same space parsing and pair selection used by the shell worker. */
public final class DeviceSelectionTest {
    public static void main(String[] args) throws Exception {
        for (int clone : new int[]{10, 128, 999}) {
            String listing = "Users:\n    UserInfo{" + clone + ":clone:30} running\n"
                + "    UserInfo{0:owner:c13} running\n";
            List<Integer> users = new ArrayList<>(DualDaemon.profileIds(listing));
            if (!DualDaemon.dualProfiles(users).equals(Arrays.asList(0, clone))) {
                throw new AssertionError("Wrong clone " + clone);
            }
        }
        reject(Collections.singletonList(0));
        reject(Arrays.asList(10, 128));
        reject(Arrays.asList(0, 10, 128));
        reject(Arrays.asList(0, 0));
        try {
            DualDaemon.profileIds("permission denied");
            throw new AssertionError("Unreadable users accepted");
        } catch (IOException expected) {
            // An unavailable user list cannot prove that a clone exists.
        }
        System.out.println("Device profile and dual-account selection passed");
    }

    private static void reject(List<Integer> users) throws Exception {
        try {
            DualDaemon.dualProfiles(users);
            throw new AssertionError("Unexpected selection: " + users);
        } catch (IOException expected) {
            // Do not substitute another space for a missing or ambiguous account.
        }
    }
}

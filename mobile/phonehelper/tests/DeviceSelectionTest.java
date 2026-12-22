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
        String spaces = "0: id=0, name=owner, type=full.SYSTEM, flags=PRIMARY (running)\n"
            + "1: id=100, name=other, type=full.SECONDARY, flags=FULL|PARALLEL_SPACE (parentId=0)\n"
            + "2: id=128, name=copy, type=full.SECONDARY, flags=CLONED_PROFILE|FULL (parentId=0) (running)\n"
            + "3: id=10, name=CLONED_PROFILE, type=profile.MANAGED, flags=MANAGED_PROFILE (parentId=0)\n"
            + "4: id=999, name=other, type=profile.CLONE, flags=PROFILE (parentId=0) (running)\n";
        if (!DualDaemon.isCloneOfOwner(spaces, 128) || !DualDaemon.isCloneOfOwner(spaces, 999) ||
            DualDaemon.isCloneOfOwner(spaces, 10) || DualDaemon.isCloneOfOwner(spaces, 100) ||
            DualDaemon.isCloneOfOwner(spaces.replace("parentId=0", "parentId=12"), 128) ||
            DualDaemon.isCloneOfOwner("Unknown command", 128)) {
            throw new AssertionError("Profile type or owner mismatch");
        }
        String main = "Display: mDisplayId=0 (organized)\n  mCurrentFocus=null\n";
        String other = "Display: mDisplayId=9\n  mCurrentFocus=Window{abc u0 package.name/.Activity}\n";
        if (DualDaemon.mainDisplay(main + other).contains("package.name") ||
            DualDaemon.mainDisplay(other + main).contains("package.name") ||
            !DualDaemon.mainDisplay(main + other).contains("mCurrentFocus=null") ||
            !DualDaemon.mainDisplay(other).isEmpty()) {
            throw new AssertionError("Virtual focus leaked into primary display detection");
        }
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

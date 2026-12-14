import java.util.Arrays;
import java.util.Collections;

public final class BackgroundResumeTest {
    public static void main(String[] args) throws Exception {
        if (DualDaemon.keyguardDismissed("  showing=true\n")
                || DualDaemon.keyguardDismissed("missing")
                || DualDaemon.keyguardDismissed("showing=false\n showing=true")
                || !DualDaemon.keyguardDismissed("KeyguardServiceDelegate\n      showing=false\n")) {
            throw new AssertionError("Unexpected keyguard decision");
        }
        PhoneBatch.Outside page = new PhoneBatch.Outside("com.hihonor.id",
            "com.hihonor.iap.core.ui.activity.IapWebActivity", 128);
        if (!DualDaemon.isHonorAccountPage(page, Arrays.asList(0, 128))
                || DualDaemon.isHonorAccountPage(page, Collections.singletonList(0))
                || DualDaemon.isHonorAccountPage(new PhoneBatch.Outside(page.packageName,
                    "OtherActivity", 128), Arrays.asList(0, 128))) {
            throw new AssertionError("Unexpected account window decision");
        }
        System.out.println("7 resume decisions passed");
    }
}

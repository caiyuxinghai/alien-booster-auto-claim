import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Only a validated snapshot is accepted after a partial stage refresh. */
public final class RewardPageRefreshTest {
    public static void main(String[] args) throws Exception {
        File xml = File.createTempFile("claimer-page-refresh", ".xml");
        try {
            write(xml, "刷新中", "待解锁");
            expectRetry(xml);
            write(xml, "8/9", "1/3");
            expectRetry(xml);
            write(xml, "已完成", "1/3");
            PhoneBatch.readPage(xml, 7, true, false);
            checkLayout(xml, node("UISwitch", "") + node("indicatorText", "本地游戏"),
                "手游模式", false);
            checkLayout(xml, node("UIPCADTaskList", "") + node("UIADSubmitText", "看广告 领时长"),
                "阶段进度未加载", true);
            checkLayout(xml, node("UISwitch", "") + node("indicatorText", "主页"),
                "没有读到三个", true);
            checkUniversalLayout(xml);
            checkShortAction(xml);
            checkLauncher();
            System.out.println("Reward page, display isolation and launcher checks passed");
        } finally {
            Files.deleteIfExists(xml.toPath());
        }
    }

    private static String node(String id, String text) {
        return "<node package=\"com.etalien.booster\" resource-id=\"com.etalien.booster:id/"
            + id + "\" text=\"" + text + "\"/>";
    }

    private static void checkShortAction(File xml) throws Exception {
        String stages = node("UIStateTitle", "已完成") + node("UIStateTitle", "1/3")
            + node("UIStateTitle", "待解锁");
        String action = node("UIADSubmitText", "点广告").replace("text=", "content-desc=")
            .replace("/>", " enabled=\"true\" bounds=\"[20,500][200,570]\"/>");
        put(xml, "<display id=\"7\">" + stages + action + "</display>");
        if (PhoneBatch.readPage(xml, 7, false, false).button == null ||
                PhoneBatch.readPage(xml, 7, true, false).button != null) {
            throw new AssertionError("Short claim text should only be used in generic mode");
        }
    }

    private static void checkLayout(File xml, String nodes, String reason,
                                    boolean retryable) throws Exception {
        String content = "<hierarchy><display id=\"7\">" + nodes + "</display></hierarchy>";
        Files.write(xml.toPath(), content.getBytes(StandardCharsets.UTF_8));
        try {
            PhoneBatch.readPage(xml, 7, true, false);
            throw new AssertionError("Accepted a page with no reward counts");
        } catch (PhoneBatch.AccountProblem problem) {
            if (!problem.getMessage().contains(reason) || problem.retryable != retryable) {
                throw new AssertionError(problem);
            }
        }
    }

    private static void expectRetry(File xml) throws Exception {
        try {
            PhoneBatch.readPage(xml, 7, true, false);
            throw new AssertionError("An inconsistent snapshot was accepted");
        } catch (PhoneBatch.AccountProblem problem) {
            if (!problem.retryable) throw problem;
        }
    }

    private static String cell(String text, int x, int y, boolean clickable) {
        return "<node package=\"com.etalien.booster\" text=\"" + text + "\" enabled=\"true\" clickable=\""
            + clickable + "\" bounds=\"[" + x + "," + y + "][" + (x + 80) + "," + (y + 40) + "]\"/>";
    }

    private static void checkUniversalLayout(File xml) throws Exception {
        String rows = cell("阶段一", 50, 100, false) + cell("已完成", 300, 90, false)
            + cell("阶段二", 50, 200, false) + cell("1 / 3", 300, 200, false)
            + cell("加油包", 50, 300, false) + cell("待解锁", 300, 310, false);
        String action = cell("点广告 领时长", 130, 410, true);
        String page = "<hierarchy>" + rows + action + "</hierarchy>";
        put(xml, page);
        PhoneBatch.Page result = PhoneBatch.readPage(xml, 0, false, true);
        if (result.total() != 10 || result.button == null || result.button[0] != 170 || result.button[1] != 430) {
            throw new AssertionError("Failed to pair stage labels with their states");
        }
        reject(xml, 7, false, true);
        reject(xml, 0, true, true);
        reject(xml, 7, false, false);
        put(xml, page.replace("<hierarchy>", "<hierarchy display-id=\"7\">"));
        reject(xml, 0, false, true);
        put(xml, page.replace("text=", "content-desc="));
        if (PhoneBatch.readPage(xml, 0, false, true).total() != 10) throw new AssertionError("Missing labels");
        put(xml, "<displays><display id=\"7\">" + page + "</display></displays>");
        if (PhoneBatch.readPage(xml, 7, false, false).total() != 10) throw new AssertionError("Missing virtual page");
        reject(xml, 8, false, false);
        reject(xml, 7, true, false);
        put(xml, "<hierarchy>" + rows + action + action + "</hierarchy>");
        reject(xml, 0, false, true);
        put(xml, page.replace("300,200", "300,100").replace("380,240", "380,140"));
        reject(xml, 0, false, true);
        put(xml, page.replace("com.etalien.booster", "other.application"));
        reject(xml, 0, false, true);
        put(xml, page.replace("clickable=\"true\"", "clickable=\"false\""));
        if (PhoneBatch.readPage(xml, 0, false, true).button != null) throw new AssertionError("Inert button");
        put(xml, "<displays><display id=\"7\"><window>" + rows + "</window><window>"
            + action + "</window></display></displays>");
        reject(xml, 7, false, false);
    }

    private static void put(File xml, String text) throws IOException {
        Files.write(xml.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void reject(File xml, int display, boolean honor, boolean plain) throws Exception {
        try {
            PhoneBatch.readPage(xml, display, honor, plain);
            throw new AssertionError("Accepted an ambiguous or wrong-display snapshot");
        } catch (IOException expected) {
            // An invalid snapshot can never reach the tap path.
        }
    }

    private static void checkLauncher() {
        String resolved = "priority=0 preferredOrder=0\ncom.android.launcher3/.Launcher\n";
        if (!"com.android.launcher3".equals(PhoneBatch.launcherFrom(resolved))
                || !PhoneBatch.launcherFrom("No activity found").isEmpty()
                || !PhoneBatch.launcherFrom("android/com.android.internal.app.ResolverActivity").isEmpty()) {
            throw new AssertionError("Invalid desktop component");
        }
    }

    private static void write(File xml, String first, String second) throws Exception {
        StringBuilder content = new StringBuilder("<hierarchy><display id=\"7\">");
        for (String text : new String[]{first, second, "待解锁"}) {
            content.append("<node package=\"com.etalien.booster\" "
                + "resource-id=\"com.etalien.booster:id/UIStateTitle\" text=\"").append(text).append("\"/>");
        }
        content.append("</display></hierarchy>");
        Files.write(xml.toPath(), content.toString().getBytes(StandardCharsets.UTF_8));
    }
}

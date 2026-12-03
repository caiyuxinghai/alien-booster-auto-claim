import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Only a validated snapshot is accepted after a partial stage refresh. */
public final class RewardPageRefreshTest {
    public static void main(String[] args) throws Exception {
        Method readPage = PhoneBatch.class.getDeclaredMethod("readPage", File.class, int.class);
        readPage.setAccessible(true);
        File xml = File.createTempFile("claimer-page-refresh", ".xml");
        try {
            write(xml, "刷新中", "待解锁");
            expectRetry(readPage, xml);
            write(xml, "8/9", "1/3");
            expectRetry(readPage, xml);
            write(xml, "已完成", "1/3");
            readPage.invoke(null, xml, 7);
            System.out.println("3 reward page snapshots checked");
        } finally {
            Files.deleteIfExists(xml.toPath());
        }
    }

    private static void expectRetry(Method readPage, File xml) throws Exception {
        try {
            readPage.invoke(null, xml, 7);
            throw new AssertionError("An inconsistent snapshot was accepted");
        } catch (InvocationTargetException wrapped) {
            if (!"AccountProblem".equals(wrapped.getCause().getClass().getSimpleName())) throw wrapped;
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

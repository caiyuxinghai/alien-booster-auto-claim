/** Failing before the history file is opened exercises the same IOException handler as a failed write. */
public final class TaskHistoryWarningTest {
    public static void main(String[] args) {
        TaskHistory.Status history = new TaskHistory.Status();
        String completed = "主号今日已领满";
        if (!completed.equals(history.withWarning(completed))) throw new AssertionError("Unexpected warning");
        history.record(0, 1, 1, "BACKGROUND", "未触碰真实历史记录", 0);
        check(history, completed);
        check(history, "已暂停");
        check(history, "网络不可用");
        if (!completed.equals(new TaskHistory.Status().withWarning(completed))) {
            throw new AssertionError("History failure leaked into the next task");
        }
        System.out.println("5 history error decisions passed");
    }

    private static void check(TaskHistory.Status history, String result) {
        if (!(result + "（有耗时记录未保存）").equals(history.withWarning(result))) {
            throw new AssertionError(result);
        }
    }
}

package UI.DSO.execution;

public record DSOExecutionConfig(int maxWorkers, int maxRetries, long ciTimeoutMs,
                                 long cdTimeoutMs, long pollIntervalMs, long stage1TimeoutMs) {
    public static DSOExecutionConfig fromSystemProperties() {
        return new DSOExecutionConfig(
                positiveInt("dso.threads", 4),
                nonNegativeInt("dso.maxRetries", 2),
                positiveLong("dso.ciTimeoutMs", 900_000L),
                positiveLong("dso.cdTimeoutMs", 1_200_000L),
                positiveLong("dso.pollIntervalMs", 5_000L),
                positiveLong("dso.stage1TimeoutMs", 900_000L));
    }
    private static int positiveInt(String k,int d){int v=Integer.getInteger(k,d);return v>0?v:d;}
    private static int nonNegativeInt(String k,int d){int v=Integer.getInteger(k,d);return v>=0?v:d;}
    private static long positiveLong(String k,long d){long v=Long.getLong(k,d);return v>0?v:d;}
}

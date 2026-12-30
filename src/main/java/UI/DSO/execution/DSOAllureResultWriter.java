package UI.DSO.execution;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;

/** Writes one synthetic Allure logical result per Run Manager test case, with three stage steps. */
public final class DSOAllureResultWriter {
    static final String RESULT_TYPE_LABEL = "dsoResultType";
    static final String STAGE_STEPS_RESULT = "stageSteps";
    static final String COORDINATOR_SHELL_RESULT = "coordinatorShell";
    private static final ObjectMapper JSON = new ObjectMapper();
    private DSOAllureResultWriter() { }

    static String stageTitle(String stage) {
        return switch (stage) {
            case "STAGE_1" -> "Stage 1 - Setup";
            case "STAGE_2" -> "Stage 2 - CI";
            case "STAGE_3" -> "Stage 3 - CD and Validation";
            default -> throw new IllegalArgumentException(stage);
        };
    }

    public static void write(String cloud, List<DSOExecutionContext> cases) {
        try {
            Path directory=Paths.get(System.getProperty("allure.results.directory","allure-results"));
            Files.createDirectories(directory);
            for (DSOExecutionContext c:cases) {
                String uuid=UUID.randomUUID().toString();
                long start=c.startedAt(), stop=Math.max(start,System.currentTimeMillis());
                Map<String,Object> result=new LinkedHashMap<>();
                result.put("uuid",uuid); result.put("name",c.testCaseName());
                result.put("fullName","DSO."+cloud+"."+c.testCaseName());
                result.put("historyId",UUID.nameUUIDFromBytes((cloud+":"+c.testCaseName()).getBytes()).toString());
                result.put("status",finalStatus(c)); result.put("stage","finished");
                result.put("start",start); result.put("stop",stop);
                result.put("labels",List.of(label("suite","DSO Stage-Wise Execution"),label("parentSuite","DSO"),label("feature",cloud.toUpperCase(Locale.ROOT)),label("host",System.getenv().getOrDefault("COMPUTERNAME", "automation-worker")),label("dsoResultType","consolidated")));
                result.put("parameters",List.of(parameter("Test Case Name",c.testCaseName()),parameter("Cloud Provider",cloud.toUpperCase(Locale.ROOT)),parameter("Technology",c.data().getTechnology()),parameter("Deployment Mode",c.data().getDeploymentMode()),parameter("CI Tool",c.data().getCiTool()),parameter("Stage 1 Retry Count",String.valueOf(c.retries("STAGE_1"))),parameter("Stage 2 Retry Count",String.valueOf(c.retries("STAGE_2"))),parameter("Stage 3 Retry Count",String.valueOf(c.retries("STAGE_3")))));
                List<Map<String,Object>> steps=new ArrayList<>();
                steps.add(stageStep(stageTitle("STAGE_1"),c,"STAGE_1"));
                steps.add(stageStep(stageTitle("STAGE_2"),c,"STAGE_2"));
                steps.add(stageStep(stageTitle("STAGE_3"),c,"STAGE_3"));
                result.put("steps",steps);
                if (!c.lastFailure().isBlank()) result.put("statusDetails",Map.of("message",c.lastFailure(),"trace",c.lastFailure(),"known",false,"muted",false,"flaky",c.retries("STAGE_1")+c.retries("STAGE_2")+c.retries("STAGE_3")>0));
                JSON.writerWithDefaultPrettyPrinter().writeValue(directory.resolve(uuid+"-result.json").toFile(),result);
            }
        } catch (Exception e) { throw new IllegalStateException("Unable to write DSO Allure logical test-case results",e); }
    }

    private static Map<String, Object> stageStep(
            String name, DSOExecutionContext c, String stage) {

        Map<String, Object> step = new LinkedHashMap<>();
        step.put("name", name);
        step.put("status", allureStatus(c.status(stage)));
        step.put("start", c.stageStarted(stage));
        step.put("stop", Math.max(c.stageStarted(stage), c.stageStopped(stage)));

        List<Map<String, Object>> attachments = attachments(c, stage);
        if (!attachments.isEmpty()) {
            step.put("attachments", attachments);
        }

        if (!c.lastFailure().isBlank()
                && ("FAILED".equals(c.status(stage))
                || "TIMED_OUT".equals(c.status(stage)))) {
            step.put("statusDetails",
                    Map.of("message", c.lastFailure(), "trace", c.lastFailure()));
        }

        return step;
    }

    private static List<Map<String, Object>> attachments(
            DSOExecutionContext c, String stage) {

        List<Map<String, Object>> attachments = new ArrayList<>();

        for (DSOExecutionContext.AttachmentRef ref : c.attachments(stage)) {
            Map<String, Object> attachment = new LinkedHashMap<>();
            attachment.put("name", ref.name());
            attachment.put("source", ref.source());
            attachment.put("type", ref.type());
            attachments.add(attachment);
        }

        return attachments;
    }

    private static String finalStatus(DSOExecutionContext c) {
        if ("TIMED_OUT".equals(c.status("STAGE_1"))||"TIMED_OUT".equals(c.status("STAGE_2"))||"TIMED_OUT".equals(c.status("STAGE_3"))) return "broken";
        if ("FAILED".equals(c.status("STAGE_1"))||"FAILED".equals(c.status("STAGE_2"))||"FAILED".equals(c.status("STAGE_3"))) return "failed";
        return "PASSED".equals(c.status("STAGE_3")) ? "passed" : "skipped";
    }
    private static String allureStatus(String status) { return switch(status) {case "PASSED"->"passed";case "FAILED"->"failed";case "TIMED_OUT"->"broken";default->"skipped";}; }
    private static Map<String,Object> label(String name,String value){return Map.of("name",name,"value",value==null?"":value);}
    private static Map<String,Object> parameter(String name,String value){return Map.of("name",name,"value",value==null?"":value,"excluded",false);}
}


package UI.DSO.execution;

import UI.DSO.helpers.DSOConstants;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class DSOExecutionContext {

    private final DSOConstants data;

    private String stage1 = "NOT_STARTED";
    private String stage2 = "NOT_STARTED";
    private String stage3 = "NOT_STARTED";

    private String lastFailure = "";

    private final long startedAt = System.currentTimeMillis();

    private final Map<String, Long> stageStarts = new ConcurrentHashMap<>();
    private final Map<String, Long> stageStops = new ConcurrentHashMap<>();
    private final Map<String, Integer> retryCounts = new ConcurrentHashMap<>();

    // Newly added: stage-specific attachment storage
    private final Map<String, List<AttachmentRef>> stageAttachments =
            new ConcurrentHashMap<>();

    // Newly added: Stage 1 checkpoint and resume URL
    private volatile int stage1Checkpoint;
    private volatile String stage1ResumeUrl = "";

    public DSOExecutionContext(DSOConstants data) {
        this.data = data;
    }

    public DSOConstants data() {
        return data;
    }

    public String testCaseName() {
        return data.getTestCaseName();
    }

    public synchronized void status(String stage, String value) {
        switch (stage) {
            case "STAGE_1" -> stage1 = value;
            case "STAGE_2" -> stage2 = value;
            case "STAGE_3" -> stage3 = value;
            default -> throw new IllegalArgumentException(stage);
        }

        long now = System.currentTimeMillis();
        stageStarts.putIfAbsent(stage, now);
        stageStops.put(stage, now);
    }

    public long startedAt() {
        return startedAt;
    }

    public long stageStarted(String stage) {
        return stageStarts.getOrDefault(stage, startedAt);
    }

    public long stageStopped(String stage) {
        return stageStops.getOrDefault(stage, stageStarted(stage));
    }

    public void retry(String stage) {
        retryCounts.merge(stage, 1, Integer::sum);
    }

    public int retries(String stage) {
        return retryCounts.getOrDefault(stage, 0);
    }

    // Newly added: checkpoint getters
    public int stage1Checkpoint() {
        return stage1Checkpoint;
    }

    public String stage1ResumeUrl() {
        return stage1ResumeUrl;
    }

    // Newly added: save Stage 1 checkpoint and resume URL
    public synchronized void stage1Checkpoint(
            int checkpoint, String resumeUrl) {

        if (checkpoint > stage1Checkpoint) {
            stage1Checkpoint = checkpoint;
        }

        if (resumeUrl != null && !resumeUrl.isBlank()) {
            stage1ResumeUrl = resumeUrl;
        }
    }

    public synchronized String status(String stage) {
        return switch (stage) {
            case "STAGE_1" -> stage1;
            case "STAGE_2" -> stage2;
            case "STAGE_3" -> stage3;
            default -> "UNKNOWN";
        };
    }

    public synchronized void failure(String value) {
        lastFailure = value == null ? "" : value;
    }

    public synchronized String lastFailure() {
        return lastFailure;
    }

    // Newly added: register an attachment for a stage
    public void addAttachment(
            String stage, String name, String type, String source) {

        if (stage == null || name == null
                || type == null || source == null) {
            return;
        }

        stageAttachments
                .computeIfAbsent(
                        stage, ignored -> new CopyOnWriteArrayList<>())
                .add(new AttachmentRef(name, type, source));
    }

    // Newly added: retrieve attachments for a stage
    public List<AttachmentRef> attachments(String stage) {
        List<AttachmentRef> attachments = stageAttachments.get(stage);

        return attachments == null
                ? List.of()
                : List.copyOf(attachments);
    }

    // Newly added: attachment metadata
    public record AttachmentRef(
            String name, String type, String source) {
    }
}

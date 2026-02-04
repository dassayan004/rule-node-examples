package org.thingsboard.rule.engine.node.rtsp;

import lombok.extern.slf4j.Slf4j;
import org.thingsboard.rule.engine.api.*;
import org.thingsboard.rule.engine.api.metadata.ComponentType;

import java.util.concurrent.TimeUnit;

@Slf4j
@RuleNode(
        type = ComponentType.ACTION,
        name = "RTSP Health Check",
        relationTypes = {"Success", "Failure"},
        configClazz = RtspHealthCheckConfig.class,
        nodeDescription = "Checks RTSP stream health using FFmpeg"
)
public class RtspHealthCheckNode implements TbNode {

    private String rtspUrlMetadataKey;
    private int timeoutSeconds;
    private int probeDurationSeconds;

    @Override
    public void init(TbContext ctx, TbNodeConfiguration configuration) {
        RtspHealthCheckConfig config =
                ctx.getConfigAs(configuration, RtspHealthCheckConfig.class);

        this.rtspUrlMetadataKey = config.getRtspUrlMetadataKey();
        this.timeoutSeconds = config.getTimeoutSeconds();
        this.probeDurationSeconds = config.getProbeDurationSeconds();
    }

    @Override
    public void onMsg(TbContext ctx, TbMsg msg) {
        String rtspUrl = msg.getMetaData().getValue(rtspUrlMetadataKey);

        if (rtspUrl == null || rtspUrl.isEmpty()) {
            log.warn("RTSP URL missing in metadata key [{}]", rtspUrlMetadataKey);
            ctx.tellNext(msg, "Failure");
            return;
        }

        ProcessBuilder pb = new ProcessBuilder(
                "ffmpeg",
                "-rtsp_transport", "tcp",
                "-stimeout", String.valueOf(timeoutSeconds * 1_000_000),
                "-i", rtspUrl,
                "-t", String.valueOf(probeDurationSeconds),
                "-f", "null", "-"
        );

        pb.redirectErrorStream(true);

        try {
            long start = System.currentTimeMillis();
            Process process = pb.start();

            boolean finished =
                    process.waitFor(timeoutSeconds + probeDurationSeconds + 2,
                            TimeUnit.SECONDS);

            int exitCode = finished ? process.exitValue() : -1;
            long latencyMs = System.currentTimeMillis() - start;

            TbMsg newMsg = TbMsg.transformMsgMetadata(msg, md -> {
                md.putValue("rtsp_status", exitCode == 0 ? "HEALTHY" : "UNHEALTHY");
                md.putValue("rtsp_exit_code", String.valueOf(exitCode));
                md.putValue("rtsp_latency_ms", String.valueOf(latencyMs));
            });

            if (exitCode == 0) {
                ctx.tellNext(newMsg, "Success");
            } else {
                ctx.tellNext(newMsg, "Failure");
            }

        } catch (Exception e) {
            log.error("RTSP health check failed", e);
            ctx.tellFailure(msg, e);
        }
    }

    @Override
    public void destroy() {
        // nothing to cleanup
    }
}

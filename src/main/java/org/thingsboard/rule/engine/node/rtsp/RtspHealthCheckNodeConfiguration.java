package org.thingsboard.rule.engine.node.rtsp;

import lombok.Data;

@Data
public class RtspHealthCheckConfig {

    /**
     * Metadata key where RTSP URL is stored
     * Example: metadata.rtspUrl
     */
    private String rtspUrlMetadataKey = "rtspUrl";

    /**
     * FFmpeg timeout in seconds
     */
    private int timeoutSeconds = 5;

    /**
     * How long to read stream (seconds)
     */
    private int probeDurationSeconds = 3;
}

package org.qs.qsutils.streamer.admin;

import org.qs.qsutils.streamer.SetupStep;

public class AdminStreamerSession {

    private final String streamerId;

    private SetupStep step;

    public AdminStreamerSession(String streamerId) {
        this.streamerId = streamerId;
    }

    public String getStreamerId() {
        return streamerId;
    }

    public SetupStep getStep() {
        return step;
    }

    public void setStep(SetupStep step) {
        this.step = step;
    }
}
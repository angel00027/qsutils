package org.qs.qsutils.streamer;

public class StreamerSetupSession {

    private String platform;
    private String user;
    private String image;
    private SetupStep step;
    private String url;
    private String targetOwner;
    public StreamerSetupSession(
            String platform,
            SetupStep step
    ) {

        this.platform = platform;
        this.step = step;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public String getPlatform() {
        return platform;
    }

    public void setPlatform(String platform) {
        this.platform = platform;
    }

    public String getUser() {
        return user;
    }

    public void setUser(String user) {
        this.user = user;
    }

    public SetupStep getStep() {
        return step;
    }

    public void setStep(SetupStep step) {
        this.step = step;
    }


}
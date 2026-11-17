package org.qs.qsutils.streamer;

public record StreamerData(

        String id,
        String owner,
        String user,
        String platform,
        String url,
        String image

) {

    // =====================================================
    // UPDATE USERNAME
    // =====================================================
    public StreamerData withUser(String newUser) {

        return new StreamerData(
                id,
                owner,
                newUser,
                platform,
                url,
                image
        );
    }

    // =====================================================
    // UPDATE URL
    // =====================================================
    public StreamerData withUrl(String newUrl) {

        return new StreamerData(
                id,
                owner,
                user,
                platform,
                newUrl,
                image
        );
    }


    public StreamerData withImage(String newImage) {
        return new StreamerData(id, owner, user, platform, url, newImage);
    }
}
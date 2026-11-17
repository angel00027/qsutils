package org.qs.qsutils.streamer;

import org.bukkit.Bukkit;
import org.qs.qsutils.Qsutils;

import java.sql.*;
import java.util.*;

public class StreamerManager {

    private final Qsutils plugin;

    // =====================================================
    // CACHE
    // =====================================================
    private final Map<String, StreamerData> streamers =
            new HashMap<>();

    private final Map<String, Set<UUID>> votesByOwner =
            new HashMap<>();

    private final Set<UUID> globalVotes =
            new HashSet<>();

    private Connection connection;
    // =====================================================
    // CONSTRUCTOR
    // =====================================================
    public StreamerManager(
            Qsutils plugin,
            Connection connection
    ) {

        this.plugin = plugin;
        this.connection = connection;

        loadSQLite();
        load();
    }

    // =====================================================
    // SQLITE INIT
    // =====================================================
    private void loadSQLite() {

        try (Statement st =
                     connection.createStatement()) {

            st.execute("""
                CREATE TABLE IF NOT EXISTS streamers (
                    id TEXT PRIMARY KEY,
                    owner TEXT NOT NULL,
                    user TEXT NOT NULL,
                    platform TEXT NOT NULL,
                    url TEXT NOT NULL,
                    image TEXT NOT NULL
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS streamer_votes (
                    owner TEXT NOT NULL,
                    uuid TEXT NOT NULL,
                    PRIMARY KEY(owner, uuid)
                )
            """);

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // LOAD
    // =====================================================
    public void load() {

        streamers.clear();
        votesByOwner.clear();
        globalVotes.clear();

        loadStreamers();
        loadVotes();

        Bukkit.getLogger().info(
                "Loaded "
                        + streamers.size()
                        + " streamers."
        );
    }

    // =====================================================
    // LOAD STREAMERS
    // =====================================================
    private void loadStreamers() {

        try (PreparedStatement ps =
                     connection.prepareStatement(
                             "SELECT * FROM streamers"
                     )) {

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {

                StreamerData data =
                        new StreamerData(
                                rs.getString("id"),
                                rs.getString("owner"),
                                rs.getString("user"),
                                rs.getString("platform"),
                                rs.getString("url"),
                                rs.getString("image")
                        );

                streamers.put(
                        data.id().toLowerCase(),
                        data
                );
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // LOAD VOTES
    // =====================================================
    private void loadVotes() {

        try (PreparedStatement ps =
                     connection.prepareStatement(
                             "SELECT * FROM streamer_votes"
                     )) {

            ResultSet rs = ps.executeQuery();

            while (rs.next()) {

                String owner =
                        rs.getString("owner");

                UUID uuid =
                        UUID.fromString(
                                rs.getString("uuid")
                        );

                votesByOwner
                        .computeIfAbsent(
                                owner.toLowerCase(),
                                k -> new HashSet<>()
                        )
                        .add(uuid);

                globalVotes.add(uuid);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // RELOAD
    // =====================================================
    public void reload() {
        load();
    }

    // =====================================================
    // SET CONNECTION (RECONECTAR SQLITE EN RELOAD)
    // =====================================================
    public void setConnection(
            Connection connection
    ) {

        this.connection = connection;
    }

    // =====================================================
    // EXISTS
    // =====================================================
    public boolean exists(String id) {

        return streamers.containsKey(
                id.toLowerCase()
        );
    }

    // =====================================================
    // GET STREAMER
    // =====================================================
    public StreamerData getStreamer(String id) {

        return streamers.get(
                id.toLowerCase()
        );
    }

    // =====================================================
    // GET STREAMER BY OWNER + PLATFORM
    // =====================================================
    public StreamerData getStreamer(
            String owner,
            String platform
    ) {

        for (StreamerData data
                : streamers.values()) {

            if (!data.owner()
                    .equalsIgnoreCase(owner)) {
                continue;
            }

            if (!data.platform()
                    .equalsIgnoreCase(platform)) {
                continue;
            }

            return data;
        }

        return null;
    }

    // =====================================================
    // GET STREAMERS
    // =====================================================
    public Collection<StreamerData> getStreamers() {

        return streamers.values();
    }

    // =====================================================
    // GET STREAMERS BY OWNER
    // =====================================================
    public List<StreamerData> getStreamersByOwner(
            String owner
    ) {

        List<StreamerData> list =
                new ArrayList<>();

        for (StreamerData data
                : streamers.values()) {

            if (data.owner()
                    .equalsIgnoreCase(owner)) {

                list.add(data);
            }
        }

        return list;
    }

    // =====================================================
    // GROUPED STREAMERS
    // =====================================================
    public Map<String, List<StreamerData>>
    getGroupedStreamers() {

        Map<String, List<StreamerData>> grouped =
                new HashMap<>();

        for (StreamerData data
                : streamers.values()) {

            grouped.computeIfAbsent(
                    data.owner().toLowerCase(),
                    k -> new ArrayList<>()
            ).add(data);
        }

        return grouped;
    }

    // =====================================================
    // ADD STREAMER
    // =====================================================
    public void addStreamer(
            String id,
            String owner,
            String user,
            String platform,
            String url,
            String image
    ) {

        StreamerData data =
                new StreamerData(
                        id,
                        owner,
                        user,
                        platform,
                        url,
                        image
                );

        streamers.put(
                id.toLowerCase(),
                data
        );

        try (PreparedStatement ps =
                     connection.prepareStatement("""
                INSERT OR REPLACE INTO streamers
                (id, owner, user, platform, url, image)
                VALUES (?, ?, ?, ?, ?, ?)
        """)) {

            ps.setString(1, id);
            ps.setString(2, owner);
            ps.setString(3, user);
            ps.setString(4, platform);
            ps.setString(5, url);
            ps.setString(6, image);

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }




    // =====================================================
    // HAS VOTED ANY
    // =====================================================
    public boolean hasVotedAny(UUID uuid) {

        return globalVotes.contains(uuid);
    }

    // =====================================================
    // REMOVE STREAMER
    // =====================================================
    public void removeStreamer(String id) {

        streamers.remove(
                id.toLowerCase()
        );

        try (PreparedStatement ps =
                     connection.prepareStatement("""
                DELETE FROM streamers
                WHERE id = ?
        """)) {

            ps.setString(1, id);

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // UPDATE IMAGE
    // =====================================================
    public void updateImageById(
            String id,
            String newImage
    ) {

        StreamerData data =
                getStreamer(id);

        if (data == null) {
            return;
        }

        StreamerData updated =
                data.withImage(newImage);

        streamers.put(
                id.toLowerCase(),
                updated
        );

        updateField(
                id,
                "image",
                newImage
        );
    }

    // =====================================================
    // UPDATE USER
    // =====================================================
    public void updateUserById(
            String id,
            String newUser
    ) {

        StreamerData data =
                getStreamer(id);

        if (data == null) {
            return;
        }

        StreamerData updated =
                data.withUser(newUser);

        streamers.put(
                id.toLowerCase(),
                updated
        );

        updateField(
                id,
                "user",
                newUser
        );
    }

    // =====================================================
    // UPDATE URL
    // =====================================================
    public void updateUrlById(
            String id,
            String newUrl
    ) {

        StreamerData data =
                getStreamer(id);

        if (data == null) {
            return;
        }

        StreamerData updated =
                data.withUrl(newUrl);

        streamers.put(
                id.toLowerCase(),
                updated
        );

        updateField(
                id,
                "url",
                newUrl
        );
    }

    // =====================================================
    // UPDATE FIELD
    // =====================================================
    private void updateField(
            String id,
            String field,
            String value
    ) {

        try (PreparedStatement ps =
                     connection.prepareStatement(
                             "UPDATE streamers SET "
                                     + field
                                     + " = ? WHERE id = ?"
                     )) {

            ps.setString(1, value);
            ps.setString(2, id);

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // HAS VOTED
    // =====================================================
    public boolean hasVoted(
            String owner,
            UUID uuid
    ) {

        return votesByOwner
                .getOrDefault(
                        owner.toLowerCase(),
                        new HashSet<>()
                )
                .contains(uuid);
    }
    // =====================================================
// ADD VOTE
// =====================================================
    public boolean addVote(
            String owner,
            UUID uuid
    ) {

        if (hasVotedAny(uuid)) {
            return false;
        }

        Set<UUID> set =
                votesByOwner.computeIfAbsent(
                        owner.toLowerCase(),
                        k -> new HashSet<>()
                );

        set.add(uuid);

        globalVotes.add(uuid);

        try (PreparedStatement ps =
                     connection.prepareStatement("""
            INSERT OR IGNORE INTO streamer_votes
            (owner, uuid)
            VALUES (?, ?)
    """)) {

            ps.setString(
                    1,
                    owner.toLowerCase()
            );

            ps.setString(
                    2,
                    uuid.toString()
            );

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return true;
    }


    // =====================================================
// REMOVE ALL VOTES FROM OWNER
// =====================================================
    public void resetVotes(String owner) {

        votesByOwner.remove(owner.toLowerCase());

        try (PreparedStatement ps =
                     connection.prepareStatement("""
            DELETE FROM streamer_votes
            WHERE owner = ?
    """)) {

            ps.setString(
                    1,
                    owner.toLowerCase()
            );

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // FORCE ADD VOTE (TESTING)
    // =====================================================
    public void addTestVote(
            String owner,
            UUID uuid
    ) {

        Set<UUID> set =
                votesByOwner.computeIfAbsent(
                        owner.toLowerCase(),
                        k -> new HashSet<>()
                );

        set.add(uuid);

        globalVotes.add(uuid);

        try (PreparedStatement ps =
                     connection.prepareStatement("""
        INSERT OR IGNORE INTO streamer_votes
        (owner, uuid)
        VALUES (?, ?)
    """)) {

            ps.setString(
                    1,
                    owner.toLowerCase()
            );

            ps.setString(
                    2,
                    uuid.toString()
            );

            ps.executeUpdate();



        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    // =====================================================
    // GET VOTES
    // =====================================================
    public int getVotes(String owner) {

        return votesByOwner
                .getOrDefault(
                        owner.toLowerCase(),
                        new HashSet<>()
                )
                .size();
    }

    // =====================================================
    // TOTAL VOTES
    // =====================================================
    public int getTotalVotes(String owner) {

        return getVotes(owner);
    }

    // =====================================================
    // TOP OWNERS
    // =====================================================
    public List<Map.Entry<String, Integer>>
    getTopOwners() {

        Map<String, Integer> map =
                new HashMap<>();

        for (StreamerData data
                : streamers.values()) {

            String owner =
                    data.owner().toLowerCase();

            map.putIfAbsent(
                    owner,
                    getTotalVotes(owner)
            );
        }

        return map.entrySet()
                .stream()
                .sorted(
                        (a, b) ->
                                Integer.compare(
                                        b.getValue(),
                                        a.getValue()
                                )
                )
                .toList();
    }

    // =====================================================
    // TOP STREAMERS
    // =====================================================
    public List<StreamerData> getTopStreamers() {

        Map<StreamerData, Integer> map =
                new HashMap<>();

        for (StreamerData data
                : streamers.values()) {

            int votes =
                    getTotalVotes(
                            data.owner()
                    );

            map.put(data, votes);
        }

        return map.entrySet()
                .stream()
                .sorted(
                        (a, b) ->
                                Integer.compare(
                                        b.getValue(),
                                        a.getValue()
                                )
                )
                .map(Map.Entry::getKey)
                .toList();
    }


    // =====================================================
// UPDATE IMAGE
// =====================================================
    public void updateImage(
            String owner,
            String platform,
            String newImage
    ) {

        StreamerData data =
                getStreamer(owner, platform);

        if (data == null) {
            return;
        }

        updateImageById(
                data.id(),
                newImage
        );
    }

    // =====================================================
// UPDATE USER
// =====================================================
    public void updateUser(
            String owner,
            String platform,
            String newUser
    ) {

        StreamerData data =
                getStreamer(owner, platform);

        if (data == null) {
            return;
        }

        updateUserById(
                data.id(),
                newUser
        );
    }

    // =====================================================
// UPDATE URL
// =====================================================
    public void updateUrl(
            String owner,
            String platform,
            String newUrl
    ) {

        StreamerData data =
                getStreamer(owner, platform);

        if (data == null) {
            return;
        }

        updateUrlById(
                data.id(),
                newUrl
        );
    }
}
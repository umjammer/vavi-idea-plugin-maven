/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.idea.plugin.maven.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;


/**
 * VersionExclusion, versions never to be suggested, listed in properties files.
 * <p>
 * Wrong versions can't be detected by rules (e.g. jitpack keeps deleted versions in its metadata,
 * byte-buddy publishes {@code *-jdk5} variants), so they are listed by hand.
 * <pre>
 * # key: groupId:artifactId (escape ':' as '\:'), artifactId may be '*' for the whole group
 * # value: comma separated version globs ('*' any characters, '?' a character)
 * com.github.umjammer\:mp3spi = 1.19.15
 * net.bytebuddy\:* = *-jdk5
 * </pre>
 * Loaded from the bundled {@value #RESOURCE} and then the user file {@link #userFile()} (both are merged).
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-02 nsano initial version <br>
 */
public class VersionExclusion {

    private static final Logger logger = Logger.getLogger(VersionExclusion.class.getName());

    static final String RESOURCE = "/META-INF/vavi-maven-exclusion.properties";

    /** key: "groupId:artifactId" or "groupId:*" */
    private final Map<String, List<Pattern>> patterns = new HashMap<>();

    /** nothing is excluded */
    public VersionExclusion() {
    }

    /** @return exclusion from the bundled resource and the user file */
    public static VersionExclusion load() {
        VersionExclusion e = new VersionExclusion();
        try (InputStream in = VersionExclusion.class.getResourceAsStream(RESOURCE)) {
            if (in != null) e.add(read(in));
        } catch (IOException | IllegalArgumentException ex) {
            logger.log(Level.WARNING, "cannot read " + RESOURCE, ex);
        }
        Path user = userFile();
        if (Files.isRegularFile(user)) {
            try (InputStream in = Files.newInputStream(user)) {
                e.add(read(in));
            } catch (IOException | IllegalArgumentException ex) {
                logger.log(Level.WARNING, "cannot read " + user, ex);
            }
        }
        return e;
    }

    /**
     * @return the user exclusion file, system property {@code vavi.idea.plugin.maven.exclusion} or
     * {@code ~/.config/vavi-idea-plugin-maven/exclusion.properties}
     */
    public static Path userFile() {
        String p = System.getProperty("vavi.idea.plugin.maven.exclusion");
        return p != null ? Path.of(p) : Path.of(System.getProperty("user.home"), ".config", "vavi-idea-plugin-maven", "exclusion.properties");
    }

    private static Properties read(InputStream in) throws IOException {
        Properties props = new Properties();
        try (Reader r = new java.io.InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(r);
        }
        return props;
    }

    /** merges entries */
    public VersionExclusion add(Properties props) {
        for (String key : props.stringPropertyNames()) {
            String k = key.trim();
            if (k.indexOf(':') < 0) {
                logger.warning("exclusion key must be groupId:artifactId (escape ':' as '\\:'), ignored: " + key);
                continue;
            }
            for (String g : props.getProperty(key).split(",")) {
                g = g.trim();
                if (!g.isEmpty()) patterns.computeIfAbsent(k, x -> new ArrayList<>()).add(glob(g));
            }
        }
        return this;
    }

    private static Pattern glob(String glob) {
        StringBuilder sb = new StringBuilder();
        for (String t : glob.split("(?=[*?])|(?<=[*?])")) {
            switch (t) {
                case "*" -> sb.append(".*");
                case "?" -> sb.append('.');
                default -> sb.append(Pattern.quote(t));
            }
        }
        return Pattern.compile(sb.toString());
    }

    /** whether the version should never be suggested */
    public boolean excludes(Gav gav, String version) {
        return matches(gav.groupId() + ":" + gav.artifactId(), version) || matches(gav.groupId() + ":*", version);
    }

    private boolean matches(String key, String version) {
        List<Pattern> ps = patterns.get(key);
        return ps != null && ps.stream().anyMatch(p -> p.matcher(version).matches());
    }

    /** @return versions without excluded ones */
    public List<String> filter(Gav gav, List<String> versions) {
        if (patterns.isEmpty()) return versions;
        return versions.stream().filter(v -> !excludes(gav, v)).toList();
    }
}

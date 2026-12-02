/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.idea.plugin.maven.core;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import vavi.idea.plugin.maven.core.repository.JitpackRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * CoreTest.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-10-01 nsano initial version <br>
 */
class CoreTest {

    @Test
    void testOrder() {
        VersionComparator c = new VersionComparator();
        assertTrue(c.compare("1.10", "1.9") > 0);
        assertTrue(c.compare("1.0-rc1", "1.0-beta2") > 0);
        assertTrue(c.compare("1.0", "1.0-rc1") > 0);
        assertTrue(c.compare("1.0-SNAPSHOT", "1.0") < 0);
        assertEquals(0, c.compare("1.0", "1.0.0"));
        assertTrue(c.compare("1.0.1", "1.0") > 0);
        assertTrue(c.compare("1.0-sp1", "1.0") > 0);
    }

    @Test
    void testStable() {
        assertTrue(VersionComparator.isStable("6.1.1"));
        assertFalse(VersionComparator.isStable("6.2.0-M1"));
        assertFalse(VersionComparator.isStable("1.0-RC2"));
        assertFalse(VersionComparator.isStable("2.0.0-SNAPSHOT"));
        assertTrue(VersionComparator.isStable("1.1.24"));
    }

    @Test
    void testParse() throws Exception {
        String xml = """
                <metadata><groupId>g</groupId><artifactId>a</artifactId><version>9</version>
                <versioning><latest>2</latest><versions><version>1</version><version>2</version></versions></versioning></metadata>""";
        assertEquals(List.of("1", "2"), MetadataParser.parseVersions(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void testNewer() {
        VersionService s = new VersionService();
        List<String> vs = List.of("3.0-M1", "2.1", "2.0", "1.0");
        assertEquals("2.1", s.newer(new Gav("g", "a"), "2.0", vs).orElseThrow());
        assertEquals("3.0-M1", s.newer(new Gav("g", "a"), "3.0-M0", vs).orElseThrow());
        assertTrue(s.newer(new Gav("g", "a"), "2.1", vs).isEmpty());
    }

    @Test
    void testMetadataPath() {
        assertEquals("org/junit/junit-bom/maven-metadata.xml", new Gav("org.junit", "junit-bom").metadataPath());
    }

    @Test
    void testJitpackStable() {
        assertFalse(VersionComparator.isStable("-8cacd12725-1"));
        assertFalse(VersionComparator.isStable("main-SNAPSHOT"));
    }

    @Test
    void testJitpackApplies() {
        VersionRepository r = new JitpackRepository();
        assertTrue(r.applies(new Gav("com.github.umjammer", "vavi-commons")));
        assertFalse(r.applies(new Gav("org.junit", "junit-bom")));
    }

    @Test
    void testServiceLoader() {
        List<String> urls = VersionService.load().stream().map(VersionRepository::url).toList();
        assertTrue(urls.contains("https://repo.maven.apache.org/maven2/"));
        assertTrue(urls.contains("https://jitpack.io/"));
    }

    @Test
    void testExclusion() {
        java.util.Properties props = new java.util.Properties();
        props.setProperty("com.github.umjammer:mp3spi", "1.19.15, 9.*");
        props.setProperty("net.bytebuddy:*", "*-jdk5");
        props.setProperty("no-colon", "1.0");
        VersionExclusion e = new VersionExclusion().add(props);
        Gav mp3spi = new Gav("com.github.umjammer", "mp3spi");
        assertEquals(List.of("1.9.14", "1.9.5"), e.filter(mp3spi, List.of("9.0", "1.19.15", "1.9.14", "1.9.5")));
        assertTrue(e.excludes(new Gav("net.bytebuddy", "byte-buddy"), "1.18.17-jdk5"));
        assertFalse(e.excludes(new Gav("net.bytebuddy", "byte-buddy"), "1.18.17"));
        assertFalse(e.excludes(new Gav("com.github.umjammer", "vavi-commons"), "1.19.15"));
        // '.' is not a wildcard
        assertFalse(e.excludes(mp3spi, "1x19x15"));
    }

    @Test
    void testExclusionBundled() {
        // bundled only, the user's own file must not affect the result
        String key = "vavi.idea.plugin.maven.exclusion";
        String old = System.getProperty(key);
        System.setProperty(key, "/no/such/exclusion.properties");
        try {
            VersionExclusion e = VersionExclusion.load();
            assertTrue(e.excludes(new Gav("net.bytebuddy", "byte-buddy"), "1.18.17-jdk5"));
            assertFalse(e.excludes(new Gav("net.bytebuddy", "byte-buddy"), "1.18.17"));
        } finally {
            if (old == null) System.clearProperty(key); else System.setProperty(key, old);
        }
    }

    /** real network, run with -Dnet=true */
    @Test
    @EnabledIfSystemProperty(named = "net", matches = "true")
    void testCentral() throws Exception {
        VersionService s = new VersionService();
        Gav gav = new Gav("org.junit.jupiter", "junit-jupiter-api");
        assertTrue(s.versions(gav).size() > 10);
        assertTrue(s.cached(gav).isPresent());
        // jitpack only
        assertTrue(s.versions(new Gav("com.github.umjammer", "vavi-commons")).contains("1.1.24"));
        // unknown artifact: 404 everywhere is not an error
        assertTrue(s.versions(new Gav("com.github.umjammer", "no-such-artifact-xyz")).isEmpty());
    }

    @Test
    void testParseArtifacts() throws Exception {
        String json = """
                {"responseHeader":{},"response":{"numFound":2,"start":0,"docs":[
                {"id":"org.eclipse.jetty.websocket:websocket-core-common","g":"org.eclipse.jetty.websocket","a":"websocket-core-common"},
                {"id":"org.eclipse.jetty.websocket:jetty-websocket-core-common","g":"org.eclipse.jetty.websocket","a":"jetty-websocket-core-common"}]}}""";
        assertEquals(List.of("websocket-core-common", "jetty-websocket-core-common"), VersionService.parseArtifacts(json));
        assertThrows(IOException.class, () -> VersionService.parseArtifacts("<html/>"));
    }

    @Test
    void testSuccessorCandidates() {
        Gav gav = new Gav("org.eclipse.jetty.websocket", "websocket-core-common");
        List<String> ids = List.of("websocket-core-common", "jetty-websocket-core-common", "websocket-core-common-tests", "jetty-websocket-core-server");
        assertEquals(List.of(new Gav("org.eclipse.jetty.websocket", "jetty-websocket-core-common")), VersionService.successorCandidates(gav, ids));
    }

    /** real network, run with -Dnet=true */
    @Test
    @EnabledIfSystemProperty(named = "net", matches = "true")
    void testSuccessor() throws Exception {
        VersionService s = new VersionService();
        Gav gav = new Gav("org.eclipse.jetty.websocket", "websocket-core-common");
        assertTrue(s.cachedSuccessor(gav, "11.0.26").isEmpty()); // nothing cached yet
        for (Gav c : VersionService.successorCandidates(gav, s.artifacts(gav.groupId()))) s.versions(c);
        Coordinate c = s.cachedSuccessor(gav, "11.0.26").orElseThrow();
        assertEquals("jetty-websocket-core-common", c.artifactId());
        assertTrue(c.version().startsWith("12."), c.version());
    }
}

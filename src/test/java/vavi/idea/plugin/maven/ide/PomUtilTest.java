/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.idea.plugin.maven.ide;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;


/**
 * PomUtilTest.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-14 nsano initial version <br>
 */
class PomUtilTest {

    @Test
    void testPropertyName() {
        assertEquals("foo.version", PomUtil.propertyName("${foo.version}"));
        assertEquals("foo.version", PomUtil.propertyName("  ${foo.version}\n"));
        assertNull(PomUtil.propertyName("1.0"));
        assertNull(PomUtil.propertyName("${a}-${b}"));
        assertNull(PomUtil.propertyName("${a}.1"));
        assertNull(PomUtil.propertyName("${}"));
        assertNull(PomUtil.propertyName(null));
    }
}

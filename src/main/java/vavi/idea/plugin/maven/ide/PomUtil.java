/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.idea.plugin.maven.ide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.intellij.psi.PsiFile;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import vavi.idea.plugin.maven.core.Gav;


/**
 * PomUtil.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-10-01 nsano initial version <br>
 */
final class PomUtil {

    private PomUtil() {}

    static boolean isPom(PsiFile file) {
        return file instanceof XmlFile x && x.getName().endsWith(".xml")
                && x.getRootTag() != null && "project".equals(x.getRootTag().getName());
    }

    /** whether the tag is a literal {@code <version>} of dependency, plugin, extension or parent */
    static boolean isVersionTag(XmlTag tag) {
        if (!"version".equals(tag.getName())) return false;
        XmlTag parent = tag.getParentTag();
        if (parent == null) return false;
        return switch (parent.getName()) {
            case "dependency", "plugin", "extension", "parent" -> true;
            default -> false;
        };
    }

    /** @return null if group or artifact is not resolvable (e.g. contains ${...}) */
    static Gav gav(XmlTag version) {
        XmlTag parent = version.getParentTag();
        if (parent == null) return null;
        String a = parent.getSubTagText("artifactId");
        String g = parent.getSubTagText("groupId");
        if (g == null && parent.getName().equals("plugin")) g = "org.apache.maven.plugins";
        if (g == null || a == null) return null;
        g = g.trim();
        a = a.trim();
        if (g.contains("${") || a.contains("${") || g.isEmpty() || a.isEmpty()) return null;
        return new Gav(g, a);
    }

    /** whether the tag is a {@code <dependency>} of the project or a profile (not managed, not of a plugin) */
    static boolean isDependencyTag(XmlTag tag) {
        if (!"dependency".equals(tag.getName())) return false;
        XmlTag dependencies = tag.getParentTag();
        if (dependencies == null || !"dependencies".equals(dependencies.getName())) return false;
        XmlTag owner = dependencies.getParentTag();
        return owner != null && ("project".equals(owner.getName()) || "profile".equals(owner.getName()));
    }

    /** @return null if group or artifact is not resolvable (e.g. contains ${...}) */
    static Gav dependencyGav(XmlTag dependency) {
        String g = dependency.getSubTagText("groupId");
        String a = dependency.getSubTagText("artifactId");
        if (g == null || a == null) return null;
        g = g.trim();
        a = a.trim();
        if (g.contains("${") || a.contains("${") || g.isEmpty() || a.isEmpty()) return null;
        return new Gav(g, a);
    }

    /** @return null if the version is not literal (property reference) */
    static String literalVersion(XmlTag version) {
        String v = version.getValue().getTrimmedText();
        return v.isEmpty() || v.contains("${") || v.startsWith("[") || v.startsWith("(") ? null : v;
    }

    private static final Pattern PROPERTY_REFERENCE = Pattern.compile("\\$\\{([^${}]+)}");

    /** @return the property name if the text is exactly one property reference {@code ${name}}, otherwise null */
    static String propertyName(String text) {
        if (text == null) return null;
        Matcher m = PROPERTY_REFERENCE.matcher(text.trim());
        return m.matches() ? m.group(1).trim() : null;
    }

    /** whether the tag is a property definition in {@code <properties>} of the project or a profile */
    static boolean isPropertyTag(XmlTag tag) {
        XmlTag properties = tag.getParentTag();
        if (properties == null || !"properties".equals(properties.getName())) return false;
        XmlTag owner = properties.getParentTag();
        return owner != null && ("project".equals(owner.getName()) || "profile".equals(owner.getName()));
    }

    /**
     * collects artifacts whose {@code <version>} is exactly a property reference {@code ${name}} in the pom.
     * @return property name to artifacts
     */
    static Map<String, List<Gav>> propertyUsages(PsiFile file) {
        Map<String, List<Gav>> r = new HashMap<>();
        for (XmlTag t : PsiTreeUtil.findChildrenOfType(file, XmlTag.class)) {
            if (!isVersionTag(t)) continue;
            String name = propertyName(t.getValue().getText());
            if (name == null) continue;
            Gav gav = gav(t);
            if (gav == null) continue;
            List<Gav> gavs = r.computeIfAbsent(name, k -> new ArrayList<>());
            if (!gavs.contains(gav)) gavs.add(gav);
        }
        return r;
    }
}

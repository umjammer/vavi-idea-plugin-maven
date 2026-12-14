/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.idea.plugin.maven.ide;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.intellij.codeInspection.LocalInspectionTool;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiFile;
import com.intellij.psi.XmlElementVisitor;
import com.intellij.psi.xml.XmlTag;
import org.jetbrains.annotations.NotNull;
import vavi.idea.plugin.maven.core.Gav;
import vavi.idea.plugin.maven.core.VersionService;


/**
 * NewerVersionInspection, highlights version tags which have newer versions.
 * <p>
 * Inspections run in a read action, so this only reads the cache and asks the holder to fetch in the background.
 * Highlighting is restarted when the versions arrive. A failed fetch is silently ignored (offline etc.).
 * <p>
 * A version given by a property reference ({@code <version>${foo.version}</version>}) is highlighted on the
 * property definition ({@code <foo.version>1.0</foo.version>}) in the same pom, because the literal and the fix are there
 * and a property shared by several artifacts gets one warning instead of one per usage.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-10-01 nsano initial version <br>
 */
public class NewerVersionInspection extends LocalInspectionTool {

    @Override
    public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
        PsiFile file = holder.getFile();
        if (!PomUtil.isPom(file)) return PsiElementVisitor.EMPTY_VISITOR;
        VersionServiceHolder holder_ = ApplicationManager.getApplication().getService(VersionServiceHolder.class);
        VersionService service = holder_.service();
        return new XmlElementVisitor() {
            /** property name to artifacts, built lazily once per pass */
            Map<String, List<Gav>> usages;

            @Override
            public void visitXmlTag(@NotNull XmlTag tag) {
                if (PomUtil.isVersionTag(tag)) {
                    Gav gav = PomUtil.gav(tag);
                    String current = PomUtil.literalVersion(tag);
                    if (gav == null || current == null) return;
                    // read action: cache only, never the network
                    Optional<List<String>> versions = service.cached(gav);
                    holder_.requestRefresh(gav, file.getProject());
                    versions.flatMap(vs -> service.newer(gav, current, vs)).ifPresent(n ->
                            holder.registerProblem(target(tag),
                                    "Newer version available: " + n, ProblemHighlightType.WEAK_WARNING, new UpdateVersionFix(n)));
                } else if (PomUtil.isPropertyTag(tag)) {
                    String current = PomUtil.literalVersion(tag);
                    if (current == null) return;
                    if (usages == null) usages = PomUtil.propertyUsages(file);
                    List<Gav> gavs = usages.get(tag.getName());
                    if (gavs == null) return;
                    // newer version to artifacts which suggest it
                    Map<String, List<Gav>> newers = new LinkedHashMap<>();
                    for (Gav gav : gavs) {
                        Optional<List<String>> versions = service.cached(gav);
                        holder_.requestRefresh(gav, file.getProject());
                        versions.flatMap(vs -> service.newer(gav, current, vs)).ifPresent(n ->
                                newers.computeIfAbsent(n, k -> new ArrayList<>()).add(gav));
                    }
                    if (newers.isEmpty()) return;
                    String message = "Newer version available: " + newers.entrySet().stream()
                            .map(e -> e.getKey() + " (" + e.getValue().stream().map(g -> g.groupId() + ":" + g.artifactId())
                                    .collect(Collectors.joining(", ")) + ")")
                            .collect(Collectors.joining(", "));
                    LocalQuickFix[] fixes = newers.keySet().stream().map(UpdateVersionFix::new).toArray(LocalQuickFix[]::new);
                    holder.registerProblem(target(tag), message, ProblemHighlightType.WEAK_WARNING, fixes);
                }
            }
        };
    }

    /** the text of the tag, or the tag itself if empty */
    private static PsiElement target(XmlTag tag) {
        PsiElement[] children = tag.getValue().getChildren();
        return children.length > 0 ? children[0] : tag;
    }
}

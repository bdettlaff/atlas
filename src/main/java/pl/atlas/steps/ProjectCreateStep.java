package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;

import pl.atlas.preparation.BackendFramework;
import pl.atlas.preparation.DesktopToolkit;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.StationPaths;

/**
 * Creates the project folder {@code <working>\<name>} of the step's INF.04 part (FR-017), with the name taken from
 * the validated snapshot (FR-013). Every part is generated from its template, copied unchanged:
 * {@code <templates>\konsolowa} (FR-017), {@code <templates>\mobilna} (FR-009, a Java Android project),
 * {@code <templates>\webowa} (FR-010, the frontend part: a Vite + React project with its {@code node_modules}), for
 * the desktop part (FR-008) the subfolder of {@code <templates>\desktopowa} named by the step's toolkit
 * ({@code javafx} or {@code swing}, FR-020; the JavaFX template bundles JavaFX in its {@code lib} folder, so no
 * internet or build cache is needed), and for the web backend part (FR-025) the subfolder of
 * {@code <templates>\webowa-backend} named by the step's framework: {@code node} (Express, Underscore.js and SQLite
 * with their {@code node_modules}) or {@code django}, whose project then gets its {@code .venv} with Django installed
 * from the bundled wheels (see {@link DjangoEnvironment}); a failed {@code .venv} fails the step and leaves the project
 * for the next delete step.
 * <p>
 * Every safety check runs before anything is written: the name is re-checked against
 * {@link ProjectNames#isValidName} (and must not be {@code bootstrap}); the template's real path must neither lie in
 * nor contain the working folder (a working folder that does not exist yet is located through the real path of its
 * nearest existing ancestor, so a refusal creates nothing). Only then is a missing working folder created; its real
 * path is taken once by {@link SafeFiles#realDirectoryUnlessLink} (a working folder that is a link is refused), the
 * overlap is checked again against it, and every write goes below that path. An existing project folder (also a
 * link) is never overwritten — it means the preceding delete failed. The copy is made into {@code <name>.atlas-nowy}
 * and then moved into place without replacing anything, so an interrupted run leaves only that sibling, which the
 * next run (or the project delete step) deletes first, removing a link there as an entry. Links inside the template
 * are skipped (see {@link SafeFiles#copyTree}). After the move the project's real path must be exactly
 * {@code <checked real working>\<name>}: a {@code <name>.atlas-nowy} swapped for a link between the copy and the move
 * is detected, and the moved link is removed as an entry, never touching its target.
 * <p>
 * Residual risks, accepted because NIO offers no way to pin a path's ancestors once resolved: a junction planted on
 * an ancestor of the working folder (or of the templates folder) after validation is accepted — the working folder
 * is then reached directly from that ancestor's real path, and the overlap check compares the redirected paths; an
 * ancestor swapped between the checks and the copy, move or post-move check is not caught; and a
 * {@code <name>.atlas-nowy} swapped for a link during the copy receives the remaining template files in the link's
 * target before the post-move check removes the link.
 */
public final class ProjectCreateStep implements StepHandler {

    /** Folder owned by the bootstrap step inside the working folder. */
    private static final String BOOTSTRAP = BootstrapStep.FOLDER;

    /** Suffix of the sibling folder the fresh copy is made in before it is moved into place. */
    static final String NEW_SUFFIX = ".atlas-nowy";

    /** Test hook run between the copy and the move, with the fresh copy's path. */
    interface BeforeMove {
        void run(Path fresh) throws IOException;
    }

    private final BeforeMove beforeMove;
    private final DjangoEnvironment django;

    public ProjectCreateStep() {
        this(fresh -> { }, new ProcessCommandRunner());
    }

    ProjectCreateStep(BeforeMove beforeMove) {
        this(beforeMove, new ProcessCommandRunner());
    }

    ProjectCreateStep(BeforeMove beforeMove, CommandRunner runner) {
        this.beforeMove = Objects.requireNonNull(beforeMove, "beforeMove");
        this.django = new DjangoEnvironment(runner);
    }

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(paths, "paths");
        Inf04Part part = step.part().orElseThrow(() -> new IllegalArgumentException(
                "Krok " + step.kind() + " wymaga części"));
        switch (part) {
            // Console (FR-017), mobile (FR-009) and web (FR-010) templates are self-contained projects copied unchanged
            case CONSOLE, MOBILE, WEB -> copyTemplate(part, paths.templates().resolve(part.templateFolder()),
                    part.displayName(), false, paths);
            case DESKTOP -> {
                // The desktop template has one subfolder per toolkit (FR-020)
                DesktopToolkit toolkit = step.toolkit().orElseThrow(() -> new IllegalArgumentException(
                        "Krok " + step.kind() + " wymaga technologii"));
                copyTemplate(part, paths.templates().resolve(part.templateFolder()).resolve(toolkit.folder()),
                        part.displayName() + " (" + toolkit.displayName() + ")", step.variantFolder(), paths);
            }
            case WEB_BACKEND -> {
                // The backend template has one subfolder per framework (FR-025)
                BackendFramework backend = step.backend().orElseThrow(() -> new IllegalArgumentException(
                        "Krok " + step.kind() + " wymaga technologii backendu"));
                Path project = copyTemplate(part,
                        paths.templates().resolve(part.templateFolder()).resolve(backend.folder()),
                        part.displayName() + " (" + backend.displayName() + ")", step.variantFolder(), paths);
                if (backend == BackendFramework.DJANGO) {
                    django.create(project, paths.templates().resolve(DjangoEnvironment.WHEELS));
                }
            }
        }
    }

    /**
     * Creates {@code <working>\<name>} as an exact copy of {@code template} and returns its checked real path;
     * {@code label} names the template in messages (e.g. {@code desktopowa (Swing)}); with {@code variantFolder}
     * the folder is {@code <name>-<template folder name>} (several technologies at once, FR-025).
     */
    private Path copyTemplate(Inf04Part part, Path template, String label, boolean variantFolder, StationPaths paths)
            throws IOException {
        if (!Files.isDirectory(template)) {
            throw new IOException("Szablon części " + label + " nie istnieje (" + template + ")");
        }
        if (!SafeFiles.containsRegularFile(template)) {
            throw new IOException("Szablon części " + label + " jest pusty (" + template + ")");
        }

        String baseName = paths.names().forPart(part);
        if (!ProjectNames.isValidName(baseName) || baseName.equalsIgnoreCase(BOOTSTRAP)) {
            throw new IOException("Nieprawidłowa nazwa projektu „" + baseName + "” — nic nie utworzono");
        }
        String name = variantFolder
                ? ProjectNames.variantFolder(baseName, template.getFileName().toString())
                : baseName;

        // FR-014 validates only the templates root; a link at the part's template could still point into working
        Path realTemplate;
        try {
            realTemplate = template.toRealPath();
        } catch (IOException e) {
            throw new IOException("Nie można ustalić położenia szablonu części " + label + " (" + reasonOf(e) + ")",
                    e);
        }
        Path working = paths.working();
        checkOverlap(realTemplate, projectedRealPath(working), label);

        try {
            Files.createDirectories(working);
        } catch (IOException e) {
            throw new IOException("Nie można utworzyć folderu roboczego (" + reasonOf(e) + ")", e);
        }
        // One real path of the working folder serves every later step, so a swap of it cannot redirect them
        Path realWorking = SafeFiles.realDirectoryUnlessLink(working).orElseThrow(() -> new IOException(
                "Folder roboczy jest dowiązaniem — nic nie utworzono (" + working + ")"));
        checkOverlap(realTemplate, realWorking, label);

        Path target = realWorking.resolve(name);
        Path fresh = realWorking.resolve(name + NEW_SUFFIX);
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Folder projektu „" + name
                    + "” już istnieje — nic nie utworzono (poprzedni projekt nie został usunięty)");
        }

        try {
            SafeFiles.deleteTree(fresh);
        } catch (IOException e) {
            throw new IOException("Nie udało się usunąć pozostałości poprzedniego przygotowania (" + reasonOf(e) + ")",
                    e);
        }

        try {
            SafeFiles.copyTree(realTemplate, fresh);
        } catch (IOException e) {
            // copyTree refuses an existing target before creating anything; then the folder is not this run's
            if (!(e instanceof FileAlreadyExistsException f && fresh.toString().equals(f.getFile()))) {
                deleteCreated(fresh, e);
            }
            throw new IOException("Nie udało się skopiować szablonu części " + label + " (" + reasonOf(e) + ")", e);
        }

        try {
            beforeMove.run(fresh);
            // No REPLACE_EXISTING: a project folder that appeared in the meantime is never overwritten
            Files.move(fresh, target);
        } catch (IOException e) {
            deleteCreated(fresh, e);
            throw new IOException("Nie udało się umieścić projektu „" + name
                    + "” — zamknij programy, które mogą go używać, i spróbuj ponownie (" + reasonOf(e) + ")", e);
        }

        // The fresh copy may have been swapped for a link before the move; then the link was moved into place
        Path expected = realWorking.resolve(name);
        if (!SafeFiles.realDirectoryUnlessLink(target).map(expected::equals).orElse(false)) {
            IOException error = new IOException("Projekt „" + name
                    + "” został podmieniony na dowiązanie — usunięto je, nic nie utworzono");
            deleteCreated(target, error);
            throw error;
        }
        return expected;
    }

    private static void checkOverlap(Path realTemplate, Path realWorking, String label) throws IOException {
        if (realTemplate.startsWith(realWorking) || realWorking.startsWith(realTemplate)) {
            throw new IOException("Szablon części " + label + " nie może leżeć w folderze roboczym ani go zawierać ("
                    + realTemplate + ")");
        }
    }

    /**
     * Real path {@code path} has, or will have once created: the real path of its nearest existing ancestor (links
     * followed) resolved with the remaining name elements.
     */
    private static Path projectedRealPath(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        Path existing = absolute;
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return absolute;
        }
        Path real;
        try {
            real = existing.toRealPath();
        } catch (IOException e) {
            throw new IOException("Nie można ustalić położenia folderu roboczego (" + reasonOf(e) + ")", e);
        }
        return real.resolve(existing.relativize(absolute).toString());
    }

    /** Removes the folder or entry this run created; best effort, any failure is attached to {@code cause}. */
    private static void deleteCreated(Path created, IOException cause) {
        try {
            SafeFiles.deleteTree(created);
        } catch (IOException e) {
            cause.addSuppressed(e);
        }
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}

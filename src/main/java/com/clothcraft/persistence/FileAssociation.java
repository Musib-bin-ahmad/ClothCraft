package com.clothcraft.persistence;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sets the computer up so that ClothCraft opens with one click:
 * <ul>
 *   <li>double-clicking a {@code .ccd} design opens it in ClothCraft
 *       (Windows: registry keys under {@code HKCU\Software\Classes}, no administrator rights needed;
 *       Linux: a desktop entry plus a MIME type);</li>
 *   <li>a "ClothCraft" launcher is put on the desktop.</li>
 * </ul>
 * The command that starts the program is built from the Java and the class path that are running
 * right now, so it works both for the built jar and when started from an IDE.
 */
public final class FileAssociation {

    /** The registry name of the file type. */
    public static final String PROG_ID = "ClothCraft.Design";
    /** The class that starts the program. */
    public static final String MAIN_CLASS = "com.clothcraft.App";

    private final String javaHome;
    private final String classPath;
    private final File home;
    private final String os;

    /** Uses the running Java, class path, home folder and operating system. */
    public FileAssociation() {
        this(System.getProperty("java.home"), System.getProperty("java.class.path"),
                new File(System.getProperty("user.home")), System.getProperty("os.name", ""));
    }

    /** For tests: everything given explicitly. */
    public FileAssociation(String javaHome, String classPath, File home, String os) {
        this.javaHome = javaHome;
        this.classPath = toAbsolute(classPath);
        this.home = home;
        this.os = os.toLowerCase(Locale.ROOT);
    }

    public boolean isWindows() {
        return os.contains("win");
    }

    public boolean isMac() {
        return os.contains("mac");
    }

    /** The Java launcher without a console window ({@code javaw.exe} on Windows). */
    public String javaLauncher() {
        String name = isWindows() ? "javaw.exe" : "java";
        return new File(new File(javaHome, "bin"), name).getPath();
    }

    /** The class path with every entry made absolute, so the command works from any folder. */
    public String getClassPath() {
        return classPath;
    }

    /**
     * The command line that opens a design, with {@code fileArgument} where the file goes
     * (e.g. {@code %1} for the registry, {@code %*} for a .bat, {@code %f} for Linux).
     */
    public String openCommand(String fileArgument) {
        return quote(javaLauncher()) + " -cp " + quote(classPath) + " " + MAIN_CLASS
                + (fileArgument == null ? "" : " " + fileArgument);
    }

    /** The {@code reg add} commands that make Windows open .ccd files with ClothCraft. */
    public List<List<String>> windowsRegistryCommands() {
        String root = "HKCU\\Software\\Classes\\";
        List<List<String>> commands = new ArrayList<>();
        commands.add(reg(root + "." + SerializationService.DESIGN_EXTENSION, PROG_ID));
        commands.add(reg(root + PROG_ID, "ClothCraft design"));
        commands.add(reg(root + PROG_ID + "\\DefaultIcon", javaLauncher() + ",0"));
        commands.add(reg(root + PROG_ID + "\\shell\\open\\command", openCommand("\"%1\"")));
        return commands;
    }

    private static List<String> reg(String key, String value) {
        return List.of("reg", "add", key, "/ve", "/d", value, "/f");
    }

    /** The text of the desktop launcher for this operating system. */
    public String launcherText() {
        if (isWindows()) {
            return "@echo off\r\n"
                    + "rem Starts ClothCraft. Drop a .ccd file on this icon to open it.\r\n"
                    + "start \"\" " + openCommand("%*") + "\r\n";
        }
        if (isMac()) {
            return "#!/bin/sh\n# Starts ClothCraft (double-click in Finder)\n"
                    + "nohup " + openCommand("\"$@\"") + " >/dev/null 2>&1 &\n";
        }
        return "[Desktop Entry]\nType=Application\nName=ClothCraft\n"
                + "Comment=Design your own shirt\n"
                + "Exec=" + openCommand("%f") + "\n"
                + "MimeType=application/x-clothcraft-design;\n"
                + "Categories=Graphics;\nTerminal=false\n";
    }

    /** Where the launcher goes: the desktop (OneDrive's desktop on Windows if that is the real one). */
    public File launcherFile() {
        File desktop = new File(home, "Desktop");
        File oneDrive = new File(home, "OneDrive" + File.separator + "Desktop");
        if (isWindows() && !desktop.isDirectory() && oneDrive.isDirectory()) {
            desktop = oneDrive;
        }
        String name = isWindows() ? "ClothCraft.bat" : isMac() ? "ClothCraft.command" : "clothcraft.desktop";
        return new File(desktop, name);
    }

    /** Writes the desktop launcher (creating the desktop folder if needed). */
    public File writeLauncher() throws IOException {
        File file = launcherFile();
        Files.createDirectories(file.getParentFile().toPath());
        Files.writeString(file.toPath(), launcherText(), StandardCharsets.UTF_8);
        file.setExecutable(true, false);
        return file;
    }

    /**
     * Registers .ccd files (Windows registry or Linux desktop entry) and writes the desktop launcher.
     *
     * @return a short report for the user
     */
    public String install() throws IOException, InterruptedException {
        StringBuilder report = new StringBuilder();
        if (isWindows()) {
            for (List<String> command : windowsRegistryCommands()) {
                run(command);
            }
            report.append("Double-clicking a .ccd file now opens it in ClothCraft.\n");
        } else if (!isMac()) {
            File apps = new File(home, ".local/share/applications");
            Files.createDirectories(apps.toPath());
            Files.writeString(new File(apps, "clothcraft.desktop").toPath(), launcherText(), StandardCharsets.UTF_8);
            File mime = new File(home, ".local/share/mime/packages");
            Files.createDirectories(mime.toPath());
            Files.writeString(new File(mime, "clothcraft.xml").toPath(),
                    "<?xml version=\"1.0\"?>\n<mime-info xmlns=\"http://www.freedesktop.org/standards/shared-mime-info\">\n"
                            + "  <mime-type type=\"application/x-clothcraft-design\">\n"
                            + "    <comment>ClothCraft design</comment>\n    <glob pattern=\"*.ccd\"/>\n"
                            + "  </mime-type>\n</mime-info>\n", StandardCharsets.UTF_8);
            tryRun(List.of("update-mime-database", new File(home, ".local/share/mime").getPath()));
            tryRun(List.of("xdg-mime", "default", "clothcraft.desktop", "application/x-clothcraft-design"));
            report.append("Double-clicking a .ccd file now opens it in ClothCraft.\n");
        } else {
            report.append("On a Mac: right-click a .ccd file → Open With → ClothCraft.command, "
                    + "“Always Open With”.\n");
        }
        File launcher = writeLauncher();
        report.append("A ClothCraft launcher was put on your desktop: ").append(launcher.getName());
        return report.toString();
    }

    private static void run(List<String> command) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (p.waitFor() != 0) {
            throw new IOException(String.join(" ", command.subList(0, 3)) + " failed: " + out);
        }
    }

    private static void tryRun(List<String> command) {
        try {
            run(command);
        } catch (IOException | InterruptedException ignored) {
            // optional helper tools; the desktop entry still works without them
        }
    }

    private static String quote(String s) {
        return "\"" + s + "\"";
    }

    private static String toAbsolute(String classPath) {
        if (classPath == null || classPath.isBlank()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (String entry : classPath.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if (!entry.isBlank()) {
                parts.add(new File(entry).getAbsolutePath());
            }
        }
        return String.join(File.pathSeparator, parts);
    }
}

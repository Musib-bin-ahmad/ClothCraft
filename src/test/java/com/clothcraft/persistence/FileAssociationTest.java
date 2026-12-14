package com.clothcraft.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The one-click setup (.ccd double-click + desktop launcher) and saving one picture. */
class FileAssociationTest {

    @TempDir
    Path tmp;

    private FileAssociation windows() {
        return new FileAssociation("C:\\Java\\jdk-25", tmp.resolve("clothcraft.jar").toString(), tmp.toFile(), "Windows 11");
    }

    @Test
    void windowsUsesJavawWithoutConsole() {
        assertTrue(windows().isWindows());
        assertTrue(windows().javaLauncher().endsWith("javaw.exe"));
    }

    @Test
    void openCommandStartsTheAppWithTheFile() {
        String command = windows().openCommand("\"%1\"");
        assertTrue(command.contains(" -cp "));
        assertTrue(command.contains(FileAssociation.MAIN_CLASS));
        assertTrue(command.endsWith("\"%1\""));
        assertTrue(command.contains("clothcraft.jar"));
    }

    @Test
    void registryLinksCcdToClothCraft() {
        List<List<String>> commands = windows().windowsRegistryCommands();
        assertEquals(4, commands.size());
        List<String> first = commands.get(0);
        assertEquals("reg", first.get(0));
        assertTrue(first.get(2).endsWith("\\.ccd"));
        assertEquals(FileAssociation.PROG_ID, first.get(5));
        List<String> open = commands.get(3);
        assertTrue(open.get(2).endsWith("\\shell\\open\\command"));
        assertTrue(open.get(5).contains("%1"));
        for (List<String> c : commands) {
            assertTrue(c.get(2).startsWith("HKCU\\"), "only the current user is changed");
        }
    }

    @Test
    void launcherIsWrittenToTheDesktop() throws Exception {
        File launcher = windows().writeLauncher();
        assertEquals("ClothCraft.bat", launcher.getName());
        assertEquals("Desktop", launcher.getParentFile().getName());
        String text = Files.readString(launcher.toPath());
        assertTrue(text.contains(FileAssociation.MAIN_CLASS));
        assertTrue(text.contains("%*"));
    }

    @Test
    void linuxLauncherIsADesktopEntryForCcdFiles() {
        FileAssociation linux = new FileAssociation("/usr/lib/jvm/25", "/opt/cc.jar", tmp.toFile(), "Linux");
        String text = linux.launcherText();
        assertTrue(text.startsWith("[Desktop Entry]"));
        assertTrue(text.contains("MimeType=application/x-clothcraft-design"));
        assertTrue(text.contains("%f"));
        assertEquals("clothcraft.desktop", linux.launcherFile().getName());
    }

    @Test
    void pictureFormatFollowsTheExtension() throws Exception {
        BufferedImage image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
        File jpg = PictureWriter.writeFile(image, tmp.resolve("shirt.jpg").toFile());
        File png = PictureWriter.writeFile(image, tmp.resolve("shirt.png").toFile());
        File plain = PictureWriter.writeFile(image, tmp.resolve("shirt").toFile());
        byte[] j = Files.readAllBytes(jpg.toPath());
        byte[] p = Files.readAllBytes(png.toPath());
        assertEquals(0xFF, j[0] & 0xFF);
        assertEquals(0xD8, j[1] & 0xFF);
        assertEquals(0x89, p[0] & 0xFF);
        assertEquals('P', p[1]);
        assertEquals("shirt.jpg", plain.getName());
        assertTrue(plain.isFile());
    }
}

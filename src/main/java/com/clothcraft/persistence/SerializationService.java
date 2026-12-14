package com.clothcraft.persistence;

import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;
import com.clothcraft.order.OrderHistory;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Saves and loads designs and the order history with Java serialization
 * (ObjectOutputStream / ObjectInputStream). Every problem is reported as a
 * {@link SaveLoadException} with a message that can be shown to the user.
 */
public class SerializationService {

    /** File extension used for saved designs. */
    public static final String DESIGN_EXTENSION = "ccd";

    /** Where pictures from opened design files are unpacked (if they are not on this computer). */
    private final File imageFolder;

    public SerializationService() {
        this(new File(System.getProperty("user.home"), ".clothcraft" + File.separator + "images"));
    }

    public SerializationService(File imageFolder) {
        this.imageFolder = imageFolder;
    }

    /**
     * Saves the design together with copies of its uploaded / generated pictures
     * ({@link DesignFile}), so the file also opens on another computer.
     */
    public void saveDesign(Shirt shirt, File file) throws SaveLoadException {
        Map<String, byte[]> images = new LinkedHashMap<>();
        for (Sticker s : shirt.getStickers()) {
            String path = s.getImagePath();
            if (s instanceof TextSticker || images.containsKey(path) || path.contains(":") && !new File(path).isFile()) {
                continue; // text, built-in graphics ("res:...") and missing files are not copied
            }
            File picture = new File(path);
            if (picture.isFile()) {
                try {
                    images.put(path, Files.readAllBytes(picture.toPath()));
                } catch (IOException e) {
                    throw new SaveLoadException("Could not read the picture " + picture.getName() + ": " + e.getMessage(), e);
                }
            }
        }
        write(new DesignFile(shirt, images), file);
    }

    /**
     * Opens a design. Files saved by older versions contain only the shirt; newer files also
     * contain the pictures, which are unpacked into the image folder when they are missing.
     */
    public Shirt loadDesign(File file) throws SaveLoadException {
        Object o = read(file);
        if (o instanceof Shirt shirt) {
            return shirt;
        }
        if (!(o instanceof DesignFile df) || df.getDesign() == null) {
            throw new SaveLoadException("The file " + file.getName() + " does not contain a ClothCraft design.");
        }
        Shirt shirt = df.getDesign();
        Map<String, String> moved = new HashMap<>();
        for (Map.Entry<String, byte[]> e : df.getImages().entrySet()) {
            if (new File(e.getKey()).isFile()) {
                continue; // the picture is already on this computer
            }
            moved.put(e.getKey(), unpack(e.getKey(), e.getValue()));
        }
        for (Sticker s : new ArrayList<>(shirt.getStickers())) {
            String to = moved.get(s.getImagePath());
            if (to != null) {
                Sticker copy = new Sticker(to, s.getArea(), s.getX(), s.getY(), s.getScale());
                s.copyLookTo(copy);
                int index = shirt.removeSticker(s);
                shirt.addSticker(index, copy);
            }
        }
        return shirt;
    }

    /** Writes an embedded picture into the image folder and returns its new path. */
    private String unpack(String originalPath, byte[] bytes) throws SaveLoadException {
        if (!imageFolder.exists() && !imageFolder.mkdirs()) {
            throw new SaveLoadException("Cannot create the folder " + imageFolder);
        }
        String name = new File(originalPath.replace('\\', '/')).getName();
        if (name.isBlank()) {
            name = "picture.png";
        }
        File target = new File(imageFolder, name);
        int n = 1;
        while (target.exists()) {
            int dot = name.lastIndexOf('.');
            target = new File(imageFolder, (dot > 0 ? name.substring(0, dot) : name) + "-" + n++ + (dot > 0 ? name.substring(dot) : ""));
        }
        try {
            Files.write(target.toPath(), bytes);
        } catch (IOException e) {
            throw new SaveLoadException("Could not unpack the picture " + name + ": " + e.getMessage(), e);
        }
        return target.getAbsolutePath();
    }

    public void saveHistory(OrderHistory history, File file) throws SaveLoadException {
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new SaveLoadException("Cannot create the folder " + parent);
        }
        write(history, file);
    }

    /** Loads the order history; a missing file simply means there are no orders yet. */
    public OrderHistory loadHistory(File file) throws SaveLoadException {
        if (!file.exists()) {
            return new OrderHistory();
        }
        Object o = read(file);
        if (!(o instanceof OrderHistory)) {
            throw new SaveLoadException("The file " + file.getName() + " does not contain an order history.");
        }
        return (OrderHistory) o;
    }

    private void write(Object object, File file) throws SaveLoadException {
        try (ObjectOutputStream out = new ObjectOutputStream(
                new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeObject(object);
        } catch (IOException e) {
            throw new SaveLoadException("Could not write " + file.getName() + ": " + e.getMessage(), e);
        }
    }

    private Object read(File file) throws SaveLoadException {
        if (!file.isFile()) {
            throw new SaveLoadException("The file " + file.getName() + " does not exist.");
        }
        // every Java serialization stream starts with the bytes AC ED; anything else is not our file
        try (java.io.InputStream head = new FileInputStream(file)) {
            if (head.read() != 0xAC || head.read() != 0xED) {
                throw new SaveLoadException("The file " + file.getName() + " is damaged or is not a ClothCraft file.");
            }
        } catch (IOException e) {
            throw new SaveLoadException("The file " + file.getName() + " cannot be read: " + e.getMessage(), e);
        }
        try (ObjectInputStream in = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(file)))) {
            return in.readObject();
        } catch (Exception | LinkageError e) { // IOException, ClassNotFoundException, ClassCastException, ...
            throw new SaveLoadException("The file " + file.getName()
                    + " is damaged or is not a ClothCraft file.", e);
        }
    }
}

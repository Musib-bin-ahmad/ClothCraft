package com.clothcraft.ai;

import java.awt.image.BufferedImage;

/** Something that turns a text prompt into a picture (an AI image service). */
public interface ImageGenerator {

    /**
     * @throws GenerationException with a message for the user if no image could be made
     */
    BufferedImage generate(String prompt) throws GenerationException;
}

package com.clothcraft.command;

import com.clothcraft.exception.InvalidDesignException;

/**
 * Command pattern: every change of the design is an object that can be executed
 * and undone. {@link CommandHistory} keeps the executed commands for undo / redo.
 */
public interface Command {

    /**
     * Applies the change.
     *
     * @throws InvalidDesignException if the change would make the design invalid;
     *                                in that case the design is left unchanged
     */
    void execute() throws InvalidDesignException;

    /** Reverts the change made by {@link #execute()}. */
    void undo();

    /** Short name shown in the Edit menu, e.g. "Change collar". */
    String getName();
}

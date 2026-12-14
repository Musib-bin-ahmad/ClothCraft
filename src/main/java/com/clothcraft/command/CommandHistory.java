package com.clothcraft.command;

import com.clothcraft.exception.InvalidDesignException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Keeps an undo stack and a redo stack (both {@link Deque}s used as stacks).
 * <ul>
 *     <li>executing a new command pushes it on the undo stack and clears the redo stack;</li>
 *     <li>undo moves the top command from the undo stack to the redo stack;</li>
 *     <li>redo moves it back.</li>
 * </ul>
 * Listeners are told about every change so the Edit menu can enable / disable
 * its Undo and Redo items.
 */
public class CommandHistory {

    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();
    private final List<Runnable> listeners = new ArrayList<>();

    /**
     * Executes the command and records it. If the command throws, nothing is recorded
     * and the redo history is kept.
     */
    public void execute(Command command) throws InvalidDesignException {
        command.execute();
        undoStack.push(command);
        redoStack.clear();
        fireChanged();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void undo() {
        if (!canUndo()) {
            return;
        }
        Command command = undoStack.pop();
        command.undo();
        redoStack.push(command);
        fireChanged();
    }

    /**
     * Re-applies the last undone command.
     *
     * @throws InvalidDesignException only if the design was changed outside the history
     *                                so that the command is no longer valid
     */
    public void redo() throws InvalidDesignException {
        if (!canRedo()) {
            return;
        }
        Command command = redoStack.peek();
        command.execute();
        redoStack.pop();
        undoStack.push(command);
        fireChanged();
    }

    /** Name of the command that Undo would revert, or null. */
    public String peekUndoName() {
        return canUndo() ? undoStack.peek().getName() : null;
    }

    /** Name of the command that Redo would re-apply, or null. */
    public String peekRedoName() {
        return canRedo() ? redoStack.peek().getName() : null;
    }

    /** Forgets everything, e.g. after File / New or File / Open. */
    public void clear() {
        undoStack.clear();
        redoStack.clear();
        fireChanged();
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void fireChanged() {
        for (Runnable r : listeners) {
            r.run();
        }
    }
}

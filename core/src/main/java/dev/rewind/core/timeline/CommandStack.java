package dev.rewind.core.timeline;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * Undo/redo command stack with a hard cap of 200 reversible commands
 * (TC-F3-M1A-01). Commands mutate a ProjectDocument; the stack stores inverse
 * closures created BEFORE the change is applied.
 */
public final class CommandStack {

    /** A reversible command. */
    public interface Command {
        String name();

        void apply(Consumer<String> doFn, Consumer<String> undoFn);
    }

    private static final int MAX_HISTORY = 200;
    private final Deque<Runnable> undoStack = new ArrayDeque<>();
    private final Deque<Runnable> redoStack = new ArrayDeque<>();
    private final Consumer<String> auditSink;

    public CommandStack(Consumer<String> auditSink) {
        this.auditSink = auditSink == null ? s -> {
        } : auditSink;
    }

    /** Execute a command via explicit do/undo closures. */
    public void execute(String name, Runnable doFn, Runnable undoFn) {
        if (doFn == null || undoFn == null) {
            throw new IllegalArgumentException("closures required");
        }
        doFn.run();
        undoStack.addLast(undoFn);
        if (undoStack.size() > MAX_HISTORY) {
            undoStack.removeFirst(); // oldest irreversible by design
        }
        redoStack.clear();
        auditSink.accept(name);
    }

    /** Record a command implemented via the Command interface. */
    public void execute(Command cmd, Consumer<String> doFn, Consumer<String> undoFn) {
        execute(cmd.name(), () -> doFn.accept(null), () -> undoFn.accept(null));
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public int undoDepth() {
        return undoStack.size();
    }

    public int redoDepth() {
        return redoStack.size();
    }

    public void undo() {
        Runnable r = undoStack.pollLast();
        if (r != null) {
            r.run();
            redoStack.addLast(r);
        }
    }

    public void redo() {
        Runnable r = redoStack.pollLast();
        if (r != null) {
            r.run();
            undoStack.addLast(r);
        }
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}

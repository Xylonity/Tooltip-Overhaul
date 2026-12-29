package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;

/// Undo and redo steps of the frame editor
final class FrameEditorHistory {

    private final Deque<Change> undo = new ArrayDeque<>();
    private final Deque<Change> redo = new ArrayDeque<>();

    private FrameEditorDocument.State current;
    private @Nullable String lastField;
    private long lastChangeAt;

    FrameEditorHistory(FrameEditorDocument.State initial) {
        current = initial;
    }

    @Nullable Step undo() {
        if (undo.isEmpty()) {
            return null;
        }

        final Change change = undo.pop();
        redo.push(change);
        return moveTo(change.before());
    }

    @Nullable Step redo() {
        if (redo.isEmpty()) {
            return null;
        }

        final Change change = redo.pop();

        undo.push(change);

        return moveTo(change.after());
    }

    private Step moveTo(Step step) {
        current = step.state();
        lastField = null;
        return step;
    }

    void record(
            FrameEditorDocument.State state,
            boolean templates,
            int selectedBefore,
            int selectedAfter,
            @Nullable String field
    ) {

        if (state.equals(current)) {
            return;
        }

        final long now = Util.getMillis();
        final boolean hasMerged = field != null && field.equals(lastField) && now - lastChangeAt < 900L && !undo.isEmpty();
        final Step stepBefore = hasMerged ? undo.pop().before() : new Step(current, templates, selectedBefore);
        undo.push(new Change(stepBefore, new Step(state, templates, selectedAfter)));
        if (undo.size() > 100) {
            undo.removeLast();
        }

        redo.clear();
        current = state;
        lastField = field;
        lastChangeAt = now;
    }

    //What the editor had, and the entry that was selected so moving through the history also shows it
    record Step(
            FrameEditorDocument.State state,
            boolean templates,
            int selected
    ) {
        ;;
    }

    private record Change(
            Step before,
            Step after
    ) {
        ;;
    }

}

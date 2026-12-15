package app.chatgpt.flow;

import java.util.List;
import java.util.Set;

/**
 * Pure decision rules for the opt-in chat navigation and read-aloud adapter.
 *
 * <p>Kept free of Android types so the rules can be unit tested on a plain JVM. The adapter in
 * {@link ConversationExtras} feeds it gesture geometry, sidebar rows and read controls, then
 * performs the platform action the rule selects.
 */
final class ChatNavigation {
    private ChatNavigation() {}

    /** Swipe direction meaning "next (older) conversation"; swiping left moves forward. */
    static final int NEXT = 1;
    /** Swipe direction meaning "previous (newer) conversation". */
    static final int PREVIOUS = -1;
    /** A two-finger gesture that belongs to someone else. */
    static final int NONE = 0;

    /** Both the attached-dialog layout and the main-window modal drawer are supported. */
    static boolean sidebarVisible(boolean attachedHeading,int dismissControls){
        return attachedHeading||dismissControls==1;
    }

    static final int RECOVERY_WAIT=0,RECOVERY_REOPEN=1,RECOVERY_STOP=2;
    /** One bounded close/reopen cycle; never toggle the drawer blindly. */
    static int drawerRecovery(boolean sidebarVisible,boolean openControlPresent,int attempt){
        if(!sidebarVisible&&openControlPresent)return RECOVERY_REOPEN;
        return attempt<10?RECOVERY_WAIT:RECOVERY_STOP;
    }

    /** No unseen read control matched. */
    static final int NO_MATCH = -1;
    /** More than one unseen read control matched; reading either would be a guess. */
    static final int AMBIGUOUS = -2;
    /** Consecutive polls a new read control must persist before it is invoked. */
    static final int STABLE_READS = 3;

    /** Peak horizontal travel per dp before a two-finger swipe counts. */
    static final float SLOP_DP = 105f;
    /** Generous gesture window; slower drags fall back to the app. */
    static final long GESTURE_MS = 900;
    /** Vertical drift per dp that makes the gesture someone else's scroll. */
    static final float ABORT_DP = 65f;

    /** True when the gesture is too old or too diagonal to be a conversation switch. */
    static boolean gestureAborted(long elapsedMs, float dy, float density) {
        return elapsedMs > GESTURE_MS || Math.abs(dy) > ABORT_DP * density;
    }

    /** Horizontal direction of a qualifying swipe, or {@link #NONE}. */
    static int direction(float dx, float dy, float density) {
        float ax = Math.abs(dx), ay = Math.abs(dy);
        if (ax < SLOP_DP * density || ax <= 2 * ay) return NONE;
        return dx < 0 ? NEXT : PREVIOUS;
    }

    /**
     * Row to open given sidebar geometry, or null when the current conversation is unknown,
     * ambiguous, or at the end of the list in {@code direction}.
     */
    static Integer neighbor(int rowCount, int selected, int selectedCount, int direction) {
        if (selectedCount != 1 || direction == 0) return null;
        int index = selected + direction;
        if (index < 0 || index >= rowCount) return null;
        return index;
    }

    /**
     * First read control that appeared after generation finished.
     *
     * @return index into {@code keys}, {@link #NO_MATCH}, or {@link #AMBIGUOUS}
     */
    static int pickFresh(List<String> keys, Set<String> previous) {
        int found = NO_MATCH;
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            if (previous.contains(key)) continue;
            if (found != NO_MATCH) return AMBIGUOUS;
            found = i;
        }
        return found;
    }
}

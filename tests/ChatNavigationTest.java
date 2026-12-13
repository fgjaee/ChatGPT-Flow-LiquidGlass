package app.chatgpt.flow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

class ChatNavigationTest {
    static void ok(boolean b, String label) { if (!b) throw new AssertionError(label); }

    static List<String> keys(String... values) { return new ArrayList<>(Arrays.asList(values)); }

    static HashSet<String> seen(String... values) { return new HashSet<>(Arrays.asList(values)); }

    public static void main(String[] args) {
        // Gesture window: slow or diagonal drags belong to the app, not the navigator.
        ok(!ChatNavigation.gestureAborted(0, 0, 1), "Start of gesture is valid");
        ok(!ChatNavigation.gestureAborted(899, 60, 1), "Gesture inside window and drift is valid");
        ok(ChatNavigation.gestureAborted(901, 0, 1), "Stale gesture is abandoned");
        ok(ChatNavigation.gestureAborted(100, 66, 1), "Vertical drift aborts");
        ok(ChatNavigation.gestureAborted(100, -66, 1), "Vertical drift aborts upward too");
        ok(!ChatNavigation.gestureAborted(100, 120, 2), "Drift limit scales with density");
        ok(ChatNavigation.gestureAborted(100, 140, 2), "Density scaled drift aborts");

        // Direction: horizontal, long enough, and dominant over vertical travel.
        ok(ChatNavigation.direction(-150, 0, 1) == ChatNavigation.NEXT, "Swipe left is next");
        ok(ChatNavigation.direction(150, 0, 1) == ChatNavigation.PREVIOUS, "Swipe right is previous");
        ok(ChatNavigation.direction(-104, 0, 1) == ChatNavigation.NONE, "Short swipe is ignored");
        ok(ChatNavigation.direction(0, 200, 1) == ChatNavigation.NONE, "Vertical swipe is ignored");
        ok(ChatNavigation.direction(-150, 80, 1) == ChatNavigation.NONE, "Diagonal swipe is ignored");
        ok(ChatNavigation.direction(-150, 74, 1) == ChatNavigation.NEXT, "Slope under 2:1 still counts");
        ok(ChatNavigation.direction(-150, 0, 2) == ChatNavigation.NONE, "Threshold scales with density");
        ok(ChatNavigation.direction(-260, 0, 2) == ChatNavigation.NEXT, "Density scaled threshold met");

        // Sidebar neighbour: exactly one current row, and a row must exist in that direction.
        ok(ChatNavigation.neighbor(5, 2, 1, ChatNavigation.NEXT) == Integer.valueOf(3), "Next row after current");
        ok(ChatNavigation.neighbor(5, 2, 1, ChatNavigation.PREVIOUS) == Integer.valueOf(1), "Previous row before current");
        ok(ChatNavigation.neighbor(5, 4, 1, ChatNavigation.NEXT) == null, "No row past the newest entry");
        ok(ChatNavigation.neighbor(5, 0, 1, ChatNavigation.PREVIOUS) == null, "No row before the oldest entry");
        ok(ChatNavigation.neighbor(5, 2, 0, ChatNavigation.NEXT) == null, "Unknown current conversation is not guessed");
        ok(ChatNavigation.neighbor(5, 2, 2, ChatNavigation.NEXT) == null, "Duplicate current rows are not guessed");
        ok(ChatNavigation.neighbor(1, 0, 1, ChatNavigation.NEXT) == null, "Single entry has no neighbour");
        ok(ChatNavigation.neighbor(5, 2, 1, ChatNavigation.NONE) == null, "No direction, no navigation");

        // Read aloud: only a control that appeared after generation finished is safe to invoke.
        ok(ChatNavigation.pickFresh(keys(), seen()) == ChatNavigation.NO_MATCH, "No read control, no action");
        ok(ChatNavigation.pickFresh(keys("a"), seen("a")) == ChatNavigation.NO_MATCH, "Already offered control is skipped");
        ok(ChatNavigation.pickFresh(keys("a"), seen()) == 0, "Fresh control is picked");
        ok(ChatNavigation.pickFresh(keys("a", "b"), seen("a")) == 1, "Fresh control after known one is picked");
        ok(ChatNavigation.pickFresh(keys("a", "b"), seen()) == ChatNavigation.AMBIGUOUS, "Two fresh controls are ambiguous");
        ok(ChatNavigation.pickFresh(keys("a", "b", "c"), seen("b", "c")) == 0, "Oldest fresh control is picked");
        ok(ChatNavigation.pickFresh(keys("a", "b", "c"), seen("a")) == ChatNavigation.AMBIGUOUS, "Two fresh controls stay ambiguous");
        ok(ChatNavigation.STABLE_READS == 3, "Read control must settle across three polls");

        System.out.println("ChatNavigationTest: all checks passed");
    }
}

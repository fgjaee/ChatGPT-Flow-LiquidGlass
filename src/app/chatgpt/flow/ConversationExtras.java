package app.chatgpt.flow;

import android.app.Activity;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inspector.WindowInspector;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.Toast;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Opt-in UI adapter. Never guesses conversation IDs or invokes private network APIs. */
final class ConversationExtras {
    static final String SWIPE = "conversation_swipe";
    static final String AUTO_READ = "auto_read_completed";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Activity activity;
    private boolean swipe, autoRead, watching, tracking, consumed, navigating;
    private float startX, startY;
    private int pendingDirection;
    private boolean synthesizing;
    private String currentTitle;
    final NativeSwipeSession nativeSwipe=new NativeSwipeSession();
    private boolean nativeSidebarReady,nativeSidebarResolving;
    Activity nativeHost(){return activity;}
    void nativeSidebarState(boolean ready,boolean resolving){nativeSidebarReady=ready;nativeSidebarResolving=resolving;}
    final NativeReadGate nativeReadGate=new NativeReadGate();
    private Runnable sidebarInstaller,readInstaller;
    private boolean sidebarAttempted,readAttempted;
    void setNativeInstallers(Runnable sidebar,Runnable read){sidebarInstaller=sidebar;readInstaller=read;}
    private ViewTreeObserver.OnWindowFocusChangeListener focusListener;
    boolean nativeReadActive(){return hostBuild==2634222 && autoRead && activity!=null
            && activity.hasWindowFocus() && !activity.isFinishing() && !activity.isDestroyed() && !navigating && !captureNativeHistory;}
    private boolean captureNativeHistory;
    private int hostBuild;
    boolean capturingNativeHistory(){return nativeSidebarReady&&activity!=null&&swipe&&captureNativeHistory;}
    private boolean needsNativeSwipe(){return hostBuild>=2634214;}
    private void clearNativeHistory(){captureNativeHistory=false;nativeSwipe.clear();}
    private static final String[] READ_LABELS = {"read aloud", "read response aloud", "read message aloud", "listen to response"};
    private long started, navTicket;
    private final Set<String> previousRead = new HashSet<>();
    private boolean generating;
    private long finishedAt;
    private String candidate;
    private int stableCount;
    private android.content.SharedPreferences remote;
    private java.util.function.Supplier<android.content.SharedPreferences> remoteSource;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener remoteListener = (p,k) -> handler.post(this::refresh);
    private final Runnable reconnect = () -> { if (activity != null && remote == null) refresh(); };
    private ContentObserver observer;

    void setRemoteSource(java.util.function.Supplier<android.content.SharedPreferences> source) { remoteSource = source; }
    private String lastSettingsReport;
    private String lastTreeReport;
    private long lastTreeLog;
    private static Method childId;
    private static boolean triedChildId;

    void resume(Activity a) {
        if (activity == a && observer != null) return;
        pause();
        activity = a;
        try {hostBuild=a.getPackageManager().getPackageInfo("com.openai.chatgpt",0).versionCode;}
        catch(Exception ignored){hostBuild=0;}
        android.util.Log.i("ConversationExtras","Host build="+hostBuild+"; native extras mapping="+(hostBuild==2634222));
        focusListener=focused->{if(!focused)resetRead();};
        try{a.getWindow().getDecorView().getViewTreeObserver().addOnWindowFocusChangeListener(focusListener);}
        catch(RuntimeException ignored){focusListener=null;}
        observer = new ContentObserver(handler) {
            @Override public void onChange(boolean self) { refresh(); }
        };
        try { a.getContentResolver().registerContentObserver(SettingsProvider.URI, false, observer); }
        catch (RuntimeException ignored) {}
        refresh();
    }

    void pause() {
        handler.removeCallbacks(poll);
        handler.removeCallbacks(reconnect);
        if (remote != null) {
            try { remote.unregisterOnSharedPreferenceChangeListener(remoteListener); } catch (RuntimeException ignored) {}
            remote = null;
        }
        if (activity != null && observer != null) {
            try { activity.getContentResolver().unregisterContentObserver(observer); }
            catch (RuntimeException ignored) {}
        }
        if(activity!=null&&focusListener!=null)try{
            ViewTreeObserver tree=activity.getWindow().getDecorView().getViewTreeObserver();
            if(tree.isAlive())tree.removeOnWindowFocusChangeListener(focusListener);
        }catch(RuntimeException ignored){}
        focusListener=null;
        activity = null;
        observer = null;
        swipe = autoRead = watching = tracking = consumed = navigating = false;
        navTicket++;
        pendingDirection = 0;
        currentTitle = null;
        clearNativeHistory();hostBuild=0;
        resetRead();
    }

    private void refresh() {
        if (activity == null) return;
        boolean s = false, r = false, connected = false;
        String source = "none";
        try {
            if (remote == null && remoteSource != null) {
                remote = remoteSource.get();
                remote.registerOnSharedPreferenceChangeListener(remoteListener);
            }
            if (remote != null && remote.getBoolean("initialized", false)) {
                s = remote.getBoolean(SWIPE, false);
                r = remote.getBoolean(AUTO_READ, false);
                connected = true;
                source = "native Xposed";
            }
        } catch (RuntimeException | LinkageError error) {
            android.util.Log.w("ConversationExtras", "Native settings unavailable", error);
            remote = null;
        }
        if (!connected) {
            try (Cursor c = activity.getContentResolver().query(SettingsProvider.URI, null, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    int si = c.getColumnIndex(SWIPE), ri = c.getColumnIndex(AUTO_READ);
                    if (si >= 0 && ri >= 0) {
                        s = c.getInt(si) != 0; r = c.getInt(ri) != 0;
                        connected = true; source = "URI fallback";
                    }
                }
            } catch (RuntimeException ignored) {}
        }
        handler.removeCallbacks(reconnect);
        if (remote == null) handler.postDelayed(reconnect, 5000);
        String report = connected ? "Settings connected via " + source + "; swipe=" + s + "; autoRead=" + r
                : "Settings unavailable; open module settings to sync native preferences";
        if (!report.equals(lastSettingsReport)) {
            android.util.Log.i("ConversationExtras", report);
            lastSettingsReport = report;
        }
        swipe = s;
        if (!swipe) { tracking = false; navigating = false; navTicket++; clearNativeHistory(); }
        if (autoRead != r) resetRead();
        autoRead = r;
        if(needsNativeSwipe()&&swipe&&!sidebarAttempted&&sidebarInstaller!=null){
            sidebarAttempted=true;sidebarInstaller.run();
        }
        if(hostBuild==2634222&&autoRead&&!readAttempted&&readInstaller!=null){
            readAttempted=true;readInstaller.run();
        }
        handler.removeCallbacks(poll);
        // Known build uses only native callback observation; never guess a historical control.
        watching = autoRead && hostBuild!=2634222;
        if (watching) handler.post(poll);
    }

    /** 0 = pass through, 1 = cancel original gesture, 2 = consume remainder. */
    int touch(Activity a, MotionEvent e) {
        if (activity != a || !swipe || synthesizing) return 0;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if(navigating&&!synthesizing){
                android.util.Log.i("ConversationExtras","Swipe transaction canceled by new touch; "+nativeSwipe.summary());
                navigating=false;navTicket++;clearNativeHistory();
            }
            consumed = tracking = false;
            pendingDirection = 0;
            return 0;
        }
        if(consumed){
            if(action==MotionEvent.ACTION_MOVE&&tracking&&e.getPointerCount()==2){
                float dx=(e.getX(0)+e.getX(1))/2-startX;
                float dy=(e.getY(0)+e.getY(1))/2-startY;
                float d=a.getResources().getDisplayMetrics().density;
                if(ChatNavigation.gestureAborted(SystemClock.uptimeMillis()-started,dy,d))tracking=false;
                else{
                    int direction=ChatNavigation.direction(dx,dy,d);
                    if(direction!=ChatNavigation.NONE){
                        tracking=false;pendingDirection=direction;
                        android.util.Log.i("ConversationExtras","Two-finger swipe recognized: "+direction);
                    }
                }
            }else if(action==MotionEvent.ACTION_POINTER_DOWN||e.getPointerCount()>2){
                tracking=false;pendingDirection=0;
            }else if(action==MotionEvent.ACTION_POINTER_UP){
                tracking=false;
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                consumed=tracking=false;
                final int direction=pendingDirection;pendingDirection=0;
                if(action==MotionEvent.ACTION_UP&&direction!=0)handler.post(()->navigate(a,direction));
            }
            return 2;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN&&e.getPointerCount()==2&&!navigating
                &&!ImeWindowCompat.isImeVisible(a.getWindow().getDecorView())
                &&(!needsNativeSwipe()||nativeSidebarReady)){
            startX=(e.getX(0)+e.getX(1))/2;
            startY=(e.getY(0)+e.getY(1))/2;
            started=SystemClock.uptimeMillis();
            // Reserve the opted-in two-finger gesture before the host drawer sees any drag.
            // Only a qualifying horizontal gesture will dispatch navigation on final lift.
            consumed=tracking=true;pendingDirection=0;
            return 1;
        }
        return 0;
    }

    private static List<View> roots(Activity a) {
        List<View> result = new ArrayList<>();
        View main = a.getWindow().getDecorView();
        if (main.isAttachedToWindow() && main.isShown()) result.add(main);
        // Public Android API: only windows in this process, with the same activity token.
        try {
            for (View root : WindowInspector.getGlobalWindowViews()) {
                if (root == main || !root.isAttachedToWindow() || !root.isShown()
                        || root.getApplicationWindowToken() == null
                        || !root.getApplicationWindowToken().equals(main.getApplicationWindowToken())
                        || !(root.getLayoutParams() instanceof WindowManager.LayoutParams)) continue;
                int type = ((WindowManager.LayoutParams)root.getLayoutParams()).type;
                if (type >= WindowManager.LayoutParams.FIRST_SUB_WINDOW
                        && type <= WindowManager.LayoutParams.LAST_SUB_WINDOW) result.add(root);
            }
        } catch (RuntimeException | LinkageError error) {
            android.util.Log.w("ConversationExtras", "Attached window enumeration unavailable: " + error.getClass().getSimpleName());
        }
        return result;
    }

    private boolean active(Activity a) {
        if (activity != a || a == null || a.isFinishing() || a.isDestroyed()) return false;
        if (a.hasWindowFocus()) return true;
        for (View root : roots(a)) if (root.hasWindowFocus()) return true;
        return false;
    }

    private void navigate(Activity a, int direction) {
        if (!active(a) || !swipe || navigating) return;
        if(needsNativeSwipe()&&!nativeSidebarReady){
            notice(a,nativeSidebarResolving?"Preparing native chat navigation.":"Native swipe mapping unavailable for this build.");
            return;
        }
        nativeReadGate.reset();
        try {
            List<Node> nodes = snapshot(a, "swipe");
            if (hasDraftOrGeneration(nodes)) { notice(a, "Finish the response or save your draft first."); return; }
            currentTitle = findToolbarTitle(a, nodes);
            if(!needsNativeSwipe()&&hasHistory(nodes)){
                clearNativeHistory();
                if(!selectNeighbor(a,nodes,direction))notice(a,"No verified adjacent chat in the visible history.");
                return;
            }
            navigating=true;
            resetRead();
            final long ticket=++navTicket;
            if(needsNativeSwipe()&&hasHistory(nodes)){
                // The drawer may already be opening because of the host gesture.
                // Reopen a fresh native composition instead of rejecting the user's swipe.
                clearNativeHistory();
                Node close=closeMenuControl(nodes);
                if(close==null){
                    failNavigation(a,"Cannot identify the open sidebar's close action.");return;
                }
                boolean accepted=close.click();
                android.util.Log.i("ConversationExtras","Swipe recovery: close existing sidebar; actionAccepted="+accepted);
                handler.postDelayed(()->awaitClosedSidebar(a,direction,ticket,0),150);
                return;
            }
            openSidebar(a,nodes,direction,ticket);
        } catch (RuntimeException e) { navigating=false;navTicket++;clearNativeHistory(); android.util.Log.w("ConversationExtras", "Navigation snapshot/action failed", e); notice(a, "Chat navigation unavailable."); }
    }

    private void failNavigation(Activity a,String message){
        navigating=false;navTicket++;clearNativeHistory();
        android.util.Log.i("ConversationExtras","Swipe transaction stopped: "+message);
        notice(a,message);
    }

    private Node closeMenuControl(List<Node> nodes){
        Node found=null;
        for(Node n:nodes){
            if(!n.clickable||n.bounds.isEmpty()||!matches(n.control,"close navigation menu","close sidebar","close drawer"))continue;
            if(found!=null)return null;
            found=n;
        }
        return found;
    }

    private void awaitClosedSidebar(Activity a,int direction,long ticket,int attempt){
        if(ticket!=navTicket||!navigating)return;
        if(!active(a)||!swipe){navigating=false;clearNativeHistory();return;}
        try{
            List<Node> fresh=snapshot(a,"drawer-recovery");
            int next=ChatNavigation.drawerRecovery(hasHistory(fresh),menuControl(fresh)!=null,attempt);
            if(next==ChatNavigation.RECOVERY_REOPEN){
                if(hasDraftOrGeneration(fresh)){failNavigation(a,"Finish the response or save your draft first.");return;}
                currentTitle=findToolbarTitle(a,fresh);
                android.util.Log.i("ConversationExtras","Swipe recovery: chat restored; opening fresh sidebar");
                openSidebar(a,fresh,direction,ticket);return;
            }
            if(next==ChatNavigation.RECOVERY_WAIT){
                handler.postDelayed(()->awaitClosedSidebar(a,direction,ticket,attempt+1),150);return;
            }
            failNavigation(a,"Swipe: sidebar did not finish closing.");
        }catch(RuntimeException error){
            android.util.Log.w("ConversationExtras","Swipe drawer recovery failed",error);
            failNavigation(a,"Swipe: sidebar recovery failed.");
        }
    }

    private void openSidebar(Activity a,List<Node> nodes,int direction,long ticket){
        if(ticket!=navTicket||!navigating)return;
        Node menu=menuControl(nodes);
        if(menu==null){failNavigation(a,"Chat navigation unavailable on this screen.");return;}
        nativeSwipe.clear();captureNativeHistory=nativeSidebarReady;
        boolean clicked=activateMenu(a,nodes,menu);
        android.util.Log.i("ConversationExtras","Sidebar lookup: found=true; actionAccepted="+clicked
                +"; nativeCapture="+captureNativeHistory);
        handler.postDelayed(()->{
            if(ticket!=navTicket||!navigating)return;
            if(!clicked&&needsNativeSwipe()&&active(a)){
                try{
                    List<Node> fresh=snapshot(a,"menu-recheck");
                    if(roots(a).size()==1&&!hasHistory(fresh)&&!nativeSwipe.hasObservation()){
                        Node retry=menuControl(fresh);
                        if(retry!=null)tapMenuIcon(a,retry);
                    }
                }catch(RuntimeException error){
                    android.util.Log.w("ConversationExtras","Sidebar opening recheck failed",error);
                }
            }
            finishNavigation(a,direction,ticket,0);
        },450);
    }

    private void finishNavigation(Activity a, int direction, long ticket, int attempt) {
        if (ticket != navTicket) return;
        if (!active(a) || !swipe) { navigating = false; clearNativeHistory();return; }
        try {
            List<Node> nodes=snapshot(a,"sidebar");
            boolean visible=hasHistory(nodes);
            if(needsNativeSwipe()){
                if(attempt==0||attempt==5)android.util.Log.i("ConversationExtras",
                        "Native swipe transaction: sidebarVisible="+visible+"; "+nativeSwipe.summary());
                if(visible&&capturingNativeHistory()&&dispatchNativeNeighbor(a,direction)){
                    navigating=false;clearNativeHistory();return;
                }
            }else if(selectNeighbor(a,nodes,direction)){
                navigating=false;clearNativeHistory();return;
            }
            if (attempt < 5) {
                handler.postDelayed(() -> finishNavigation(a, direction, ticket, attempt+1), 350);
                return;
            }
        } catch (RuntimeException error) {
            android.util.Log.w("ConversationExtras","Sidebar transaction inspection failed",error);
        }
        String reason=needsNativeSwipe()?nativeSwipe.reason(direction):"no verified adjacent chat";
        String detail=nativeSwipe.summary();
        navigating=false;clearNativeHistory();
        android.util.Log.i("ConversationExtras","Navigation unavailable; build="+hostBuild+"; "+reason+"; "+detail);
        notice(a,"Swipe: "+reason+".");
    }

    private Node menuControl(List<Node> nodes) {
        Node found = null;
        for (Node n : nodes) {
            // The label is a content description, not arbitrary conversation text.
            if (n.attached || !n.enabled || !matches(n.control, "navigation menu", "open sidebar",
                    "open navigation menu", "open menu", "show sidebar", "toggle sidebar")) continue;
            if (found != null) return null;
            found = n;
        }
        return found;
    }

    private boolean activateMenu(Activity a, List<Node> nodes, Node menu) {
        if (!active(a) || menu.bounds.isEmpty()) return false;
        Node target = menu;
        // Compose icon semantics often live below the actual clickable button.
        for (int depth = 0; depth < 5 && target != null; depth++) {
            if (target.clickable && target.click()) {
                android.util.Log.i("ConversationExtras", "Sidebar opened via semantic click depth=" + depth);
                return true;
            }
            Node parent = null;
            for (Node n : nodes) if (n.view == target.view && n.provider == target.provider
                    && n.id == target.parent && n.id != target.id) { parent = n; break; }
            if (parent == null || !parent.bounds.contains(menu.bounds)
                    || parent.bounds.width() > menu.bounds.width()*3L
                    || parent.bounds.height() > menu.bounds.height()*3L) break;
            target = parent;
        }
        // For modern builds, wait for the asynchronous menu recheck before any fallback tap.
        return !needsNativeSwipe()&&tapMenuIcon(a,menu);
    }

    private boolean tapMenuIcon(Activity a,Node menu){
        if(!active(a)||menu.attached||!menu.enabled||menu.bounds.isEmpty())return false;
        // Only tap the uniquely identified, enabled navigation icon, never a guessed coordinate.
        View decor = a.getWindow().getDecorView();
        int[] origin = new int[2];
        decor.getLocationOnScreen(origin);
        float x = menu.bounds.exactCenterX() - origin[0];
        float y = menu.bounds.exactCenterY() - origin[1];
        float density = a.getResources().getDisplayMetrics().density;
        if (x < 0 || y < 0 || x >= decor.getWidth() || y >= decor.getHeight()
                || x > decor.getWidth()*0.35f || y > Math.max(160*density, decor.getHeight()*0.2f)
                || menu.bounds.width() > 120*density || menu.bounds.height() > 120*density) return false;
        long time = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(time, time+1, MotionEvent.ACTION_UP, x, y, 0);
        down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        synthesizing = true;
        try {
            boolean accepted = a.dispatchTouchEvent(down);
            accepted = a.dispatchTouchEvent(up) || accepted;
            android.util.Log.i("ConversationExtras", "Sidebar labeled-icon tap dispatched=" + accepted);
            return accepted;
        } finally {
            synthesizing = false;
            down.recycle(); up.recycle();
        }
    }

    private static Node parentOf(List<Node> nodes, Node child) {
        for (Node n : nodes) if (n.view == child.view && n.provider == child.provider
                && n.root == child.root && n.id == child.parent && n.id != child.id) return n;
        return null;
    }

    private static Node clickAncestor(List<Node> nodes, Node label) {
        Node n = label;
        for (int i=0; n!=null && i<6; i++) {
            if (n.clickable) return n;
            Node parent = parentOf(nodes,n);
            if (parent == null || !parent.bounds.contains(label.bounds)
                    || parent.bounds.height() > Math.max(label.bounds.height()*4L, 1L)) return null;
            n = parent;
        }
        return null;
    }

    private static boolean isHeading(Node n, String label) {
        return !n.clickable && matches(n.label,label);
    }

    private static boolean hasHistory(List<Node> nodes) {
        boolean attachedHeading=false;
        int closeControls=0;
        for(Node n:nodes){
            if(n.attached&&isHeading(n,"chats"))attachedHeading=true;
            // Fold/342 uses an in-window modal drawer, not an attached dialog.
            // Its native dismiss action has the exact accessible label observed on device.
            if(n.clickable&&!n.bounds.isEmpty()&&matches(n.control,"close navigation menu","close sidebar","close drawer"))
                closeControls++;
        }
        return ChatNavigation.sidebarVisible(attachedHeading,closeControls);
    }

    private static String findToolbarTitle(Activity a,List<Node> nodes) {
        float d=a.getResources().getDisplayMetrics().density;
        int width=a.getWindow().getDecorView().getWidth();
        String title=null;
        for (Node n:nodes) {
            if (n.attached || n.text.isEmpty() || n.editable || n.bounds.isEmpty()
                    || n.bounds.centerY()>160*d || n.bounds.centerX()<width*.22f
                    || n.bounds.centerX()>width*.78f || n.bounds.height()>64*d
                    || !safeControl(n.text).isEmpty()) continue;
            if (title!=null && !title.equals(n.label)) return null;
            title=n.label;
        }
        return title;
    }

    private boolean dispatchNativeNeighbor(Activity a,int direction){
        if(!capturingNativeHistory()||!active(a))return false;
        Runnable action=nativeSwipe.take(direction);if(action==null)return false;
        clearNativeHistory();resetRead();
        try{
            action.run();
            android.util.Log.i("ConversationExtras","Native adjacent row action dispatched");
            a.getWindow().getDecorView().performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }catch(RuntimeException e){
            android.util.Log.w("ConversationExtras","Native adjacent action failed",e);
            notice(a,"Chat navigation action failed.");
        }
        return true;
    }

    private boolean selectNeighbor(Activity a, List<Node> nodes, int direction) {
        if(needsNativeSwipe())return false;
        Node heading=null;
        for (Node n:nodes) if (n.attached && isHeading(n,"chats")) {
            if (heading!=null) return false;
            heading=n;
        }
        if (heading==null) return false;
        // Only visible rows BELOW the Chats heading in the attached sidebar.
        // Pinned, Home, Dot and More above the heading are never candidates.
        List<Node> rows=new ArrayList<>();
        java.util.Map<Node,String> titles=new java.util.HashMap<>();
        float d=a.getResources().getDisplayMetrics().density;
        int bottom=heading.root.getHeight();
        int[] origin=new int[2]; heading.root.getLocationOnScreen(origin);
        bottom+=origin[1];
        for (Node n:nodes) {
            if (n.root!=heading.root || n.text.isEmpty() || n.editable || n.bounds.isEmpty()
                    || n.bounds.top<heading.bounds.bottom || n.bounds.bottom>bottom-52*d
                    || matches(n.label,"see all","new","search","settings","pinned","chats")) continue;
            Node action=clickAncestor(nodes,n);
            if (action==null || action.bounds.height()>96*d || action.bounds.width()<96*d
                    || action.bounds.top<heading.bounds.bottom || action.bounds.bottom>bottom-52*d) continue;
            String old=titles.get(action);
            if (old!=null && !old.equals(n.label)) { titles.put(action,""); continue; }
            if (!titles.containsKey(action)) { rows.add(action); titles.put(action,n.label); }
        }
        rows.removeIf(n -> titles.get(n).isEmpty());
        rows.sort((x,y)->Integer.compare(x.bounds.centerY(),y.bounds.centerY()));
        int selected=-1, selectedCount=0;
        for (int i=0;i<rows.size();i++) {
            Node row=rows.get(i);
            boolean marked=row.selected;
            for (Node child:nodes) if (child.selected && child.root==row.root
                    && clickAncestor(nodes,child)==row) marked=true;
            if (marked) { selected=i; selectedCount++; }
        }
        if(selectedCount==0&&currentTitle!=null){
            for(int i=0;i<rows.size();i++)if(currentTitle.equals(titles.get(rows.get(i)))){selected=i;selectedCount++;}
        }
        android.util.Log.i("ConversationExtras","History rows="+rows.size()+"; currentMatches="+selectedCount+"; direction="+direction);
        Integer adjacent=ChatNavigation.neighbor(rows.size(),selected,selectedCount,direction);
        if(adjacent==null||adjacent==selected)return false;
        int targetIndex=adjacent;
        Node target=rows.get(targetIndex);
        if (!target.click()) return false;
        android.util.Log.i("ConversationExtras","Adjacent conversation action accepted");
        resetRead();
        a.getWindow().getDecorView().performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        return true;
    }

    private static boolean hasDraftOrGeneration(List<Node> nodes) {
        for (Node n : nodes) if ((n.editable && !n.text.isEmpty()) || stop(n)) return true;
        return false;
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!watching || activity == null) return;
            try {
                if (active(activity) && !navigating) {
                    List<Node> nodes = snapshot(activity,"poll");
                    if (hasHistory(nodes) || roots(activity).size()>1) resetRead();
                    else inspectRead(nodes);
                } else resetRead();
            }
            catch (RuntimeException error) { android.util.Log.w("ConversationExtras", "Playback inspection failed: " + error.getClass().getSimpleName()); resetRead(); }
            if (watching) handler.postDelayed(this, 600);
        }
    };

    private void resetRead() {
        nativeReadGate.reset();
        generating = false; finishedAt = 0; candidate = null; stableCount = 0;
        previousRead.clear();
    }

    private void inspectRead(List<Node> nodes) {
        boolean busy = false;
        List<Node> reads = new ArrayList<>();
        for (Node n : nodes) {
            if (stop(n)) busy = true;
            if (n.readAction != 0 && !reads.contains(n)) reads.add(n);
            else if (matches(n.control,READ_LABELS)) {
                Node parent=clickAncestor(nodes,n);
                if (parent!=null && parent.readAction==0 && !reads.contains(parent)) {
                    parent.readAction=AccessibilityNodeInfo.ACTION_CLICK;
                    reads.add(parent);
                }
            }
        }
        if (busy) {
            if (!generating) {
                android.util.Log.i("ConversationExtras", "Response generation observed");
                previousRead.clear();
                for (Node n : reads) previousRead.add(n.key());
            }
            generating = true; finishedAt = 0; candidate = null; stableCount = 0;
            return;
        }
        if (!generating) return;
        if (finishedAt == 0) finishedAt = SystemClock.uptimeMillis();
        if (SystemClock.uptimeMillis() - finishedAt > 6000) { resetRead(); return; }
        List<String> keys = new ArrayList<>(reads.size());
        for (Node n : reads) keys.add(n.key());
        int picked = ChatNavigation.pickFresh(keys, previousRead);
        // Ambiguous or empty: never read an arbitrary message.
        if (picked < 0) { candidate = null; stableCount = 0; return; }
        Node next = reads.get(picked);
        if (!next.key().equals(candidate)) { candidate = next.key(); stableCount = 1; return; }
        if (++stableCount < ChatNavigation.STABLE_READS) return;
        resetRead();
        android.util.Log.i("ConversationExtras", "Native read aloud action accepted=" + next.perform(next.readAction));
    }

    private static boolean stop(Node n) {
        return matches(n.label, "stop generating", "stop generation", "stop response", "stop streaming", "stop responding", "stop generating response");
    }

    private static Node unique(List<Node> nodes, String... names) {
        Node found = null;
        for (Node n : nodes) if (n.clickable && matches(n.label, names)) {
            if (found != null) return null;
            found = n;
        }
        return found;
    }

    private static boolean matches(String value, String... names) {
        for (String name : names) if (name.equals(value)) return true;
        return false;
    }

    private static String text(CharSequence s) { return s == null ? "" : s.toString().trim(); }
    private static void notice(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    private static final class Node {
        final View view;
        final AccessibilityNodeProvider provider;
        final int id, parent, row;
        int readAction;
        final View root;
        final boolean attached;
        final boolean item, selected, clickable, editable, enabled;
        final String label, text, control, actions,resourceId;
        final Rect bounds = new Rect();
        Node(View view, AccessibilityNodeProvider p, int id, int parent, AccessibilityNodeInfo info, View root, boolean attached) {
            this.view = view; provider = p; this.id = id; this.parent = parent;
            this.root=root; this.attached=attached;
            resourceId=info.getViewIdResourceName();
            text = ConversationExtras.text(info.getText());
            String desc = ConversationExtras.text(info.getContentDescription());
            label = (desc.isEmpty() ? text : desc).toLowerCase(Locale.ROOT);
            info.getBoundsInScreen(bounds);
            control = safeControl(desc);
            StringBuilder actionNames = new StringBuilder();
            for (AccessibilityNodeInfo.AccessibilityAction ac : info.getActionList()) {
                String safe = safeControl(ConversationExtras.text(ac.getLabel()));
                if (!safe.isEmpty()) actionNames.append(ac.getId()).append(":").append(safe).append(",");
            }
            actions = actionNames.toString();
            enabled = info.isEnabled();
            selected = info.isSelected(); clickable = info.isClickable() && enabled;
            editable = info.isEditable();
            AccessibilityNodeInfo.CollectionItemInfo ci = info.getCollectionItemInfo();
            item = ci != null; row = ci == null ? -1 : ci.getRowIndex();
            int action = clickable && matches(label, READ_LABELS) ? AccessibilityNodeInfo.ACTION_CLICK : 0;
            for (AccessibilityNodeInfo.AccessibilityAction ac : info.getActionList())
                if (matches(ConversationExtras.text(ac.getLabel()).toLowerCase(Locale.ROOT), READ_LABELS))
                    action = ac.getId();
            readAction = info.isEnabled() ? action : 0;
        }
        String key() { return System.identityHashCode(view) + ":" + id + ":" + readAction; }
        boolean click() { return perform(AccessibilityNodeInfo.ACTION_CLICK); }
        boolean perform(int action) {
            try {
                if (provider != null) return provider.performAction(id, action, null);
                return view.performAccessibilityAction(action, null);
            } catch (RuntimeException ignored) { return false; }
        }
    }

    // Only fixed UI-control vocabulary is logged. No chat titles, message text, or drafts.
    private static String safeControl(String raw) {
        String v = raw.toLowerCase(Locale.ROOT).trim();
        if (v.length() > 64) return "";
        if (v.matches("(open|close|show|hide|toggle|expand|collapse) (the )?(sidebar|menu|navigation menu|drawer|chat history|history)")
                || v.matches("(sidebar|menu|navigation|navigation menu|drawer|chat history|history|new chat|search chats|search|more|more options|options|read aloud|read response aloud|read message aloud|listen to response|chats|pinned|stop|stop generating|stop generation|stop response|stop streaming|stop responding|send|send message|copy|copy response|good response|bad response|thumbs up|thumbs down|regenerate|retry|voice mode|start voice mode|microphone|dictate|chatgpt|back|play|pause|stop reading|stop reading aloud)")) return v;
        return "";
    }

    private static final class Scan {
        int views, providers, virtual, visibleVirtual, children, resolved, nullNodes, hiddenNodes, clickable, rows, selected, stops, reads, roots;
        View root;
        boolean attached;
        final StringBuilder controls = new StringBuilder();
        final StringBuilder structure = new StringBuilder();
    }

    private List<Node> snapshot(Activity a, String reason) {
        List<Node> out = new ArrayList<>();
        Scan scan = new Scan();
        List<View> windowRoots=roots(a);
        scan.roots=windowRoots.size();
        // Inspect attached roots first so a long main conversation cannot exhaust the scan budget.
        for (int i=windowRoots.size()-1;i>=0;i--) {
            scan.root=windowRoots.get(i);
            scan.attached=scan.root!=a.getWindow().getDecorView();
            walkView(scan.root,out,scan);
        }
        for (Node n : out) {
            if (n.clickable) scan.clickable++;
            if (!"poll".equals(reason) && (n.item || n.selected || n.clickable || !n.control.isEmpty()) && scan.structure.length() < 2200) {
                scan.structure.append(n.attached?"dialog ":"main ").append("id=").append(n.id).append(" parent=").append(n.parent)
                    .append(" row=").append(n.row).append(" selected=").append(n.selected)
                    .append(" click=").append(n.clickable).append(" enabled=").append(n.enabled)
                    .append(" bounds=").append(n.bounds.toShortString()).append(" textPresent=")
                    .append(!n.text.isEmpty()).append("; ");
            }
            if (n.item) scan.rows++;
            if (n.selected) scan.selected++;
            if (stop(n)) scan.stops++;
            if (n.readAction != 0) scan.reads++;
            if ((!n.control.isEmpty() || !n.actions.isEmpty()) && scan.controls.length() < 1300) {
                scan.controls.append(n.id).append("@").append(n.bounds.toShortString())
                    .append(" ").append(n.control).append(" click=").append(n.clickable)
                    .append(" actions=").append(n.actions).append("; ");
            }
        }
        String report = "roots="+scan.roots+" views=" + scan.views + " providers=" + scan.providers + " virtual=" + scan.virtual
                + " visibleVirtual=" + scan.visibleVirtual + " children=" + scan.children + " resolved=" + scan.resolved
                + " nullNodes=" + scan.nullNodes + " hiddenNodes=" + scan.hiddenNodes + " nodes=" + out.size()
                + " clickable=" + scan.clickable + " rows=" + scan.rows + " selected=" + scan.selected
                + " stop=" + scan.stops + " read=" + scan.reads;
        long now = SystemClock.uptimeMillis();
        if (!"poll".equals(reason) || (!report.equals(lastTreeReport) && now-lastTreeLog >= 3000)) {
            android.util.Log.i("ConversationExtras", "UI " + reason + ": " + report);
            if (scan.controls.length() > 0) android.util.Log.i("ConversationExtras", "Controls: " + scan.controls);
            if (scan.structure.length() > 0) android.util.Log.i("ConversationExtras", "Structure: " + scan.structure);
            lastTreeReport = report; lastTreeLog = now;
        }
        return out;
    }

    private static void walkView(View v, List<Node> out, Scan scan) {
        if (!v.isShown() || out.size() >= 350 || scan.views >= 500) return;
        scan.views++;
        AccessibilityNodeProvider p = v.getAccessibilityNodeProvider();
        if (p != null) {
            scan.providers++;
            walkVirtual(v, p, View.NO_ID, Integer.MIN_VALUE, new HashSet<Integer>(), out, 0, scan);
            return;
        }
        AccessibilityNodeInfo info = v.createAccessibilityNodeInfo();
        if (info != null) {
            try { if (info.isVisibleToUser()) out.add(new Node(v, null, View.NO_ID, Integer.MIN_VALUE, info, scan.root, scan.attached)); }
            finally { info.recycle(); }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i=0; i<g.getChildCount() && out.size()<350; i++) walkView(g.getChildAt(i), out, scan);
        }
    }

    private static void walkVirtual(View v, AccessibilityNodeProvider p, int id, int parent,
                                    Set<Integer> seen, List<Node> out, int depth, Scan scan) {
        if (depth > 32 || seen.size() >= 350 || out.size() >= 350 || !seen.add(id)) return;
        AccessibilityNodeInfo info = p.createAccessibilityNodeInfo(id);
        if (info == null) { scan.nullNodes++; return; }
        scan.virtual++;
        try {
            if (info.isVisibleToUser()) { scan.visibleVirtual++; out.add(new Node(v, p, id, parent, info, scan.root, scan.attached)); }
            else scan.hiddenNodes++;
            scan.children += info.getChildCount();
            for (int i=0; i<info.getChildCount(); i++) {
                Integer child = virtualChild(info, i);
                if (child != null && child != View.NO_ID && child != Integer.MAX_VALUE) {
                    scan.resolved++;
                    walkVirtual(v, p, child, id, seen, out, depth+1, scan);
                }
            }
        } finally { info.recycle(); }
    }

    private static Integer virtualChild(AccessibilityNodeInfo info, int index) {
        try {
            if (!triedChildId) {
                triedChildId = true;
                childId = AccessibilityNodeInfo.class.getDeclaredMethod("getChildId", int.class);
                childId.setAccessible(true);
            }
            if (childId != null) return (int)(((Long)childId.invoke(info, index)) >>> 32);
        } catch (ReflectiveOperationException | RuntimeException error) {
            android.util.Log.w("ConversationExtras", "Virtual accessibility child IDs unavailable", error);
            childId = null;
        }
        return null;
    }
}

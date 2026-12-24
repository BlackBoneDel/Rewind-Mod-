package dev.rewind.core.capture;

import dev.rewind.test.Case;
import dev.rewind.test.Mini;

/** loadingScreenBehavior state machine (Q27). */
public final class LoadingSkipTest implements Case {
    @Override
    public void run() {
        LoadingSkipStateMachine asIs =
                new LoadingSkipStateMachine(LoadingSkipStateMachine.Mode.RECORD_AS_IS);
        asIs.onLoadingScreenStarted();
        Mini.isTrue(asIs.shouldCapture(), "RECORD_AS_IS captures loading screens");
        asIs.onWorldRendered();
        Mini.isTrue(asIs.shouldCapture(), "world captured");

        LoadingSkipStateMachine skip =
                new LoadingSkipStateMachine(LoadingSkipStateMachine.Mode.SKIP_UNTIL_WORLD_RENDER);
        skip.onLoadingScreenStarted();
        Mini.eq(LoadingSkipStateMachine.Phase.WAITING_WORLD, skip.phase(), "waiting world");
        Mini.isTrue(!skip.shouldCapture(), "loading frames dropped");
        skip.onWorldRendered();
        Mini.eq(LoadingSkipStateMachine.Phase.WORLD, skip.phase(), "world phase");
        Mini.isTrue(skip.shouldCapture(), "world frames kept");
        skip.onMenuOpened();
        Mini.isTrue(skip.shouldCapture(), "menus captured again after disconnect");
        skip.onLoadingScreenStarted();
        Mini.isTrue(!skip.shouldCapture(), "second loading screen skipped too");
    }
}

package com.happypuppy.simplesnake

import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIScene
import org.robovm.apple.uikit.UISceneConnectionOptions
import org.robovm.apple.uikit.UISceneSession
import org.robovm.apple.uikit.UIWindowScene
import org.robovm.apple.uikit.UIWindowSceneDelegateAdapter
import org.robovm.objc.annotation.CustomClass

/**
 * UIScene lifecycle adapter for the libGDX iOS backend.
 *
 * iOS 27 refuses to launch apps built with its SDK that do not adopt the UIScene lifecycle
 * ("UIScene life cycle is required for apps built with this SDK"), but gdx-backend-robovm 1.14.x
 * still creates its UIWindow in application:didFinishLaunching and relies on the app-delegate
 * lifecycle callbacks. Once a scene manifest is present UIKit stops sending those callbacks to the
 * app delegate, so this delegate (a) attaches the backend's window to the incoming window scene
 * and (b) forwards active/inactive/foreground events to [IOSLauncher], which hands them to the
 * backend so the game still gets resume() and pause().
 *
 * Referenced by name from Info.plist (UISceneDelegateClassName) and kept by robovm.xml
 * forceLinkClasses, since nothing in Java code instantiates it.
 */
@CustomClass("IOSSceneDelegate")
class IOSSceneDelegate : UIWindowSceneDelegateAdapter() {

    private fun launcher(): IOSLauncher? =
        UIApplication.getSharedApplication().delegate as? IOSLauncher

    override fun willConnect(
        scene: UIScene,
        session: UISceneSession,
        connectionOptions: UISceneConnectionOptions,
    ) {
        val windowScene = scene as? UIWindowScene ?: return
        val appLauncher = launcher() ?: return
        val window = appLauncher.iosApplication?.uiWindow ?: return
        window.windowScene = windowScene
        setWindow(window)
        window.makeKeyAndVisible()
        appLauncher.refreshSafeAreaInsets()
        DispatchQueue.getMainQueue().async { appLauncher.refreshSafeAreaInsets() }
    }

    override fun sceneWillEnterForeground(scene: UIScene) {
        val appLauncher = launcher() ?: return
        appLauncher.refreshSafeAreaInsets()
        appLauncher.willEnterForeground(UIApplication.getSharedApplication())
    }

    override fun sceneDidBecomeActive(scene: UIScene) {
        val appLauncher = launcher() ?: return
        appLauncher.refreshSafeAreaInsets()
        appLauncher.didBecomeActive(UIApplication.getSharedApplication())
    }

    override fun sceneWillResignActive(scene: UIScene) {
        launcher()?.willResignActive(UIApplication.getSharedApplication())
    }
}

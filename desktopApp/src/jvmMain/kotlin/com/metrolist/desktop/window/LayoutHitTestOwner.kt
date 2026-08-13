@file:Suppress("UNCHECKED_CAST")

package com.metrolist.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.packFloats

@Composable
fun rememberLayoutHitTestOwner(window: ComposeWindow): LayoutHitTestOwner =
    remember(window) {
        try {
            val delegateField = window.javaClass.getDeclaredField("delegate").apply { trySetAccessible() }
            val delegate = delegateField.get(window)

            val layerField = delegate.javaClass.getDeclaredField("layer").apply { trySetAccessible() }
            val layer = layerField.get(delegate)

            val sceneField = layer.javaClass.getDeclaredField("scene").apply { trySetAccessible() }
            val scene = sceneField.get(layer) ?: error("no scene")

            val sceneClassName = scene.javaClass.name
            if (sceneClassName.contains("CanvasLayersComposeSceneImpl")) {
                CanvasLayersLayoutHitTestOwner(scene)
            } else if (sceneClassName.contains("PlatformLayersComposeSceneImpl")) {
                PlatformLayersLayoutHitTestOwner(scene)
            } else {
                DummyLayoutHitTestOwner
            }
        } catch (e: Exception) {
            DummyLayoutHitTestOwner
        }
    }

interface LayoutHitTestOwner {
    fun hitTest(
        x: Float,
        y: Float,
    ): Boolean = false
}

internal object DummyLayoutHitTestOwner : LayoutHitTestOwner

internal abstract class ReflectLayoutHitTestOwner : LayoutHitTestOwner {
    protected val hitTestResultClass = Class.forName("androidx.compose.ui.node.HitTestResult")
    private val pointerInputModifierNodeClass = Class.forName("androidx.compose.ui.node.PointerInputModifierNode")

    protected fun <T> getLayoutNode(rootNodeOwner: T): T {
        val owner = rootNodeOwner!!.javaClass.getMethod("getOwner").invoke(rootNodeOwner)
        return owner.javaClass.getMethod("getRoot").invoke(owner) as T
    }

    protected fun <T> T.layoutNodeHitTest(
        x: Float,
        y: Float,
    ): Boolean {
        try {
            val result = hitTestResultClass.getDeclaredConstructor().newInstance()

            val hitTestMethod =
                this!!.javaClass.methods.firstOrNull {
                    it.name.startsWith("hitTest") &&
                        it.parameterCount == 4 &&
                        it.parameterTypes[1] == hitTestResultClass
                } ?: return false

            val offsetLong = packFloats(x, y)
            val type3 = hitTestMethod.parameterTypes[2]
            val arg3 =
                if (type3 == Boolean::class.java || type3 == Boolean::class.javaPrimitiveType) {
                    false
                } else {
                    2 // Mouse (PointerType.Mouse)
                }

            hitTestMethod.invoke(this, offsetLong, result, arg3, true)

            val resultList = result as List<*>
            val lastNode = resultList.lastOrNull()
            return pointerInputModifierNodeClass.isInstance(lastNode)
        } catch (e: Exception) {
            return false
        }
    }
}

internal class PlatformLayersLayoutHitTestOwner<T>(
    private val scene: T,
) : ReflectLayoutHitTestOwner() {
    private val sceneClass = Class.forName("androidx.compose.ui.scene.PlatformLayersComposeSceneImpl")

    private val mainOwnerRef =
        sceneClass.getDeclaredMethod("getMainOwner").let {
            it.trySetAccessible()
            it.invoke(scene)!!
        }

    override fun hitTest(
        x: Float,
        y: Float,
    ): Boolean = getLayoutNode(mainOwnerRef).layoutNodeHitTest(x, y)
}

internal class CanvasLayersLayoutHitTestOwner<T>(
    private val scene: T,
) : ReflectLayoutHitTestOwner() {
    private val sceneClass = Class.forName("androidx.compose.ui.scene.CanvasLayersComposeSceneImpl")
    private val layerClass =
        sceneClass.declaredClasses.first {
            it.name ==
                "androidx.compose.ui.scene.CanvasLayersComposeSceneImpl\$AttachedComposeSceneLayer"
        }

    private val mainOwnerRef =
        sceneClass.getDeclaredField("mainOwner").let {
            it.trySetAccessible()
            it.get(scene)!!
        }

    private val layers =
        sceneClass.getDeclaredField("_layersCopyCache").let {
            it.trySetAccessible()
            it.get(scene)
        }

    private val focusedLayerField =
        sceneClass.getDeclaredField("focusedLayer").apply {
            trySetAccessible()
        }

    private val layerOwnerField =
        layerClass
            .getDeclaredField("owner")
            .apply {
                trySetAccessible()
            }

    private val layerIsInBoundMethod =
        layerClass
            .declaredMethods
            .firstOrNull { it.name.startsWith("isInBounds") }
            ?.apply {
                trySetAccessible()
            }

    override fun hitTest(
        x: Float,
        y: Float,
    ): Boolean {
        val layersList = layers as? List<*> ?: return false
        val layersCopy = layersList.toList()
        layersCopy.fastForEachReversed { layer ->
            if (layer != null) {
                if (layerIsInBoundMethod?.invoke(layer, packFloats(x, y)) == true) {
                    val layerOwner = layerOwnerField.get(layer)!!
                    return getLayoutNode(layerOwner).layoutNodeHitTest(x, y)
                } else if (layer == focusedLayerField.get(scene)) {
                    return false
                }
            }
        }
        return getLayoutNode(mainOwnerRef).layoutNodeHitTest(x, y)
    }
}

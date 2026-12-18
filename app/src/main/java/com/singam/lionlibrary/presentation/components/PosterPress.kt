package com.singam.lionlibrary.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/** combinedClickable creates the ripple and spring only when a card receives an interaction. */
internal data object PosterPress : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource) = PressNode(interactionSource)

    class PressNode(private val source: InteractionSource) : DelegatingNode(), LayoutModifierNode {
        private val scale = Animatable(1f)

        init {
            delegate(ripple().create(source))
        }

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.filterIsInstance<PressInteraction>().collectLatest {
                    scale.animateTo(
                        if (it is PressInteraction.Press) .955f else 1f,
                        spring(dampingRatio = .6f, stiffness = Spring.StiffnessMedium),
                    )
                }
            }
        }

        override fun MeasureScope.measure(
            measurable: Measurable,
            constraints: Constraints,
        ): MeasureResult {
            val child = measurable.measure(constraints)
            return layout(child.width, child.height) {
                child.placeWithLayer(0, 0) {
                    scaleX = scale.value
                    scaleY = scale.value
                }
            }
        }
    }
}

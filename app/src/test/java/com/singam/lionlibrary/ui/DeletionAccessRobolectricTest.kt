package com.singam.lionlibrary.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import com.singam.lionlibrary.domain.repository.DeletionPreview
import com.singam.lionlibrary.presentation.common.DeletionUiState
import com.singam.lionlibrary.presentation.components.DeletionDialog
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeletionAccessRobolectricTest {
    @get:Rule val compose = createComposeRule()
    private val tree = DocumentsContract.buildTreeDocumentUri("fixture", "disk:Shows")
    private val other = DocumentsContract.buildTreeDocumentUri("fixture", "disk:Shows/Neighbor")
    private val resolver
        get() = RuntimeEnvironment.getApplication().contentResolver

    private var selection: Uri? = null
    private var confirmed = 0
    private var dismissed = 0

    private fun show() {
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry =
                    object : ActivityResultRegistry() {
                        override fun <I, O> onLaunch(
                            requestCode: Int,
                            contract: ActivityResultContract<I, O>,
                            input: I,
                            options: ActivityOptionsCompat?,
                        ) {
                            assertEquals(
                                DocumentsContract.buildDocumentUriUsingTree(tree, "disk:Shows"),
                                input,
                            )
                            dispatchResult(
                                requestCode,
                                if (selection == null) Activity.RESULT_CANCELED
                                else Activity.RESULT_OK,
                                Intent().setData(selection),
                            )
                        }
                    }
            }
        val preview =
            DeletionPreview(
                "token",
                "Example",
                "Shows/Example",
                true,
                2,
                libraryTreeUri = tree.toString(),
            )
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                LionLibraryTheme {
                    DeletionDialog(DeletionUiState(preview), { confirmed++ }, { dismissed++ })
                }
            }
        }
    }

    @Test
    fun readOnlyGrantRequiresExactRootThenSeparateConfirmation() {
        resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        show()
        compose.onNodeWithText("Delete folder").assertDoesNotExist()
        selection = other
        compose.onNodeWithText("Choose folder").performClick()
        compose.onNodeWithText("Delete folder").assertDoesNotExist()
        assertEquals(false, resolver.persistedUriPermissions.any { it.isWritePermission })
        selection = tree
        compose.onNodeWithText("Choose folder").performClick()
        compose.onNodeWithText("Shows/Example").assertExists()
        assertEquals(0, confirmed)
        compose.onNodeWithText("Delete folder").performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun cancellingPickerNeverConfirms() {
        show()
        compose.onNodeWithText("Choose folder").performClick()
        compose.runOnIdle {
            assertEquals(1, dismissed)
            assertEquals(0, confirmed)
        }
    }

    @Test
    fun existingWriteGrantSkipsOnlyThePicker() {
        resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        show()
        compose.onNodeWithText("Choose folder").assertDoesNotExist()
        compose.onNodeWithText("Delete folder").assertExists()
        assertEquals(0, confirmed)
    }
}

package de.joeld.partyspiele

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.util.Locale

@Composable
fun tr(@StringRes id: Int, vararg args: Any): String {
    val text = stringResource(id)
    return if (args.isEmpty()) text else String.format(Locale.GERMAN, text, *args)
}

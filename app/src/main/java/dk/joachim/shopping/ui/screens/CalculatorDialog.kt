package dk.joachim.shopping.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dk.joachim.shopping.R

@Composable
internal fun CalculatorDialog(
    calculator: CalculatorState,
    onCalculatorChange: (CalculatorState) -> Unit,
    onDismiss: () -> Unit
) {
    val title = stringResource(R.string.calculator_title)
    val expression = calculator.expression
    val result = calculator.runningResult

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .semantics { paneTitle = title },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, stringResource(R.string.close))
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = when {
                                expression.isEmpty() -> stringResource(R.string.calculator_example)
                                result == null -> stringResource(R.string.calculator_division_by_zero)
                                else -> stringResource(R.string.calculator_sum, result.replace('.', ','))
                            },
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState(), reverseScrolling = true)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            maxLines = 1,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (result == null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = expression.replace('.', ','),
                            modifier = Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true),
                            minLines = 1,
                            maxLines = 1,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row {
                    val keyModifier = Modifier.weight(1f)
                    CalculatorKey("C", Modifier.weight(2f), stringResource(R.string.calculator_clear)) {
                        onCalculatorChange(CalculatorState())
                    }
                    CalculatorKey("⌫", keyModifier, stringResource(R.string.calculator_delete)) {
                        onCalculatorChange(calculator.delete())
                    }
                    CalculatorKey(
                        CalculatorOperation.DIVIDE.symbol,
                        keyModifier,
                        stringResource(R.string.calculator_divide)
                    ) {
                        onCalculatorChange(calculator.select(CalculatorOperation.DIVIDE))
                    }
                }
                val digitRows = listOf(
                    Triple(7..9, CalculatorOperation.MULTIPLY, R.string.calculator_multiply),
                    Triple(4..6, CalculatorOperation.SUBTRACT, R.string.calculator_subtract),
                    Triple(1..3, CalculatorOperation.ADD, R.string.calculator_add)
                )
                for ((digits, rowOperation, operationLabel) in digitRows) {
                    Row {
                        val keyModifier = Modifier.weight(1f)
                        for (digit in digits) {
                            val key = digit.toString()
                            CalculatorKey(key, keyModifier) {
                                onCalculatorChange(calculator.enter(key))
                            }
                        }
                        CalculatorKey(rowOperation.symbol, keyModifier, stringResource(operationLabel)) {
                            onCalculatorChange(calculator.select(rowOperation))
                        }
                    }
                }
                Row {
                    val keyModifier = Modifier.weight(1f)
                    CalculatorKey("0", Modifier.weight(2f)) {
                        onCalculatorChange(calculator.enter("0"))
                    }
                    CalculatorKey(",", keyModifier, stringResource(R.string.calculator_decimal)) {
                        onCalculatorChange(calculator.enter("."))
                    }
                    CalculatorKey(
                        "=",
                        keyModifier,
                        stringResource(R.string.calculator_equals),
                        emphasized = true
                    ) {
                        onCalculatorChange(calculator.equalsResult())
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorKey(
    label: String,
    modifier: Modifier,
    accessibilityLabel: String? = null,
    emphasized: Boolean = false,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Button(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
        },
        modifier = modifier
            .padding(horizontal = 3.dp)
            .heightIn(min = 48.dp),
        colors = if (emphasized) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(
            text = label,
            modifier = if (accessibilityLabel == null) {
                Modifier
            } else {
                Modifier.clearAndSetSemantics { contentDescription = accessibilityLabel }
            },
            style = MaterialTheme.typography.titleLarge
        )
    }
}

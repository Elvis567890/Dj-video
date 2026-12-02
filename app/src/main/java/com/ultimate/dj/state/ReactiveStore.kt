package com.ultimate.dj.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

class Signal<T>(private val state: MutableState<T>) {
    var value: T
        get() = state.value
        set(v) { state.value = v }
}

class FloatSignal(private val state: MutableFloatState) {
    var value: Float
        get() = state.floatValue
        set(v) { state.floatValue = v }
}

class IntSignal(private val state: MutableIntState) {
    var value: Int
        get() = state.intValue
        set(v) { state.intValue = v }
}

class LongSignal(private val state: MutableLongState) {
    var value: Long
        get() = state.longValue
        set(v) { state.longValue = v }
}

@Composable
fun <T> rememberSignal(initial: T): Signal<T> =
    remember { Signal(mutableStateOf(initial)) }

@Composable
fun rememberFloatSignal(initial: Float): FloatSignal =
    remember { FloatSignal(mutableFloatStateOf(initial)) }

@Composable
fun rememberIntSignal(initial: Int): IntSignal =
    remember { IntSignal(mutableIntStateOf(initial)) }

@Composable
fun rememberLongSignal(initial: Long): LongSignal =
    remember { LongSignal(mutableLongStateOf(initial)) }

@Composable
fun <T> rememberDerived(calculation: () -> T): State<T> =
    remember { derivedStateOf(calculation) }

@Composable
fun ObserveEffect(vararg keys: Any?, effect: suspend () -> Unit) {
    LaunchedEffect(*keys) { effect() }
}

package com.mihua.practice_question_app.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.unit.Velocity

/** 抽屉已展开时吞掉剩余 fling：ModalBottomSheet 的 onPostFling 会无条件用甩动速度 settle，把抽屉弹出去。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberExpandedSheetFlingBlocker(sheetState: SheetState): NestedScrollConnection =
    remember(sheetState) {
        object : NestedScrollConnection {
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                if (sheetState.currentValue == SheetValue.Expanded) available else Velocity.Zero
        }
    }

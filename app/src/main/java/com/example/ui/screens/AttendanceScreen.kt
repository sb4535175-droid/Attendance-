package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AttendanceStatus
import com.example.model.DayOfWeekKey
import com.example.model.DefaultRosterData
import com.example.model.StudentAttendance
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalAttendanceColors

@Composable
fun AttendanceScreen(
    allStudents: List<StudentAttendance>,
    selectedDay: DayOfWeekKey,
    selectedClass: String,
    searchQuery: String,
    isBusy: Boolean,
    isCompact: Boolean,
    onSelectDay: (DayOfWeekKey) -> Unit,
    onSelectClass: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleStatus: (StudentAttendance, AttendanceStatus) -> Unit,
    onMarkFiltered: (List<StudentAttendance>, AttendanceStatus) -> Unit,
    onAddStudent: (String, String, String, String) -> Unit,
    onDeleteStudent: (StudentAttendance) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var studentToDelete by remember { mutableStateOf<StudentAttendance?>(null) }

    val availableClasses = remember(allStudents) {
        val dynamic = allStudents.map { it.className }.filter { it.isNotBlank() }
        listOf(DefaultRosterData.ALL_CLASSES) + (DefaultRosterData.CLASSES + dynamic).distinct()
    }

    val filteredStudents = remember(allStudents, selectedClass, searchQuery) {
        val query = searchQuery.trim().lowercase()
        allStudents.filter { student ->
            val matchClass = selectedClass == DefaultRosterData.ALL_CLASSES || student.className == selectedClass
            val matchSearch = query.isEmpty() ||
                student.name.lowercase().contains(query) ||
                student.regNo.lowercase().contains(query) ||
                student.slNo.toString().contains(query)
            matchClass && matchSearch
        }
    }

    val presentCount = remember(filteredStudents, selectedDay) {
        filteredStudents.count { it.statusFor(selectedDay) == AttendanceStatus.PRESENT }
    }
    val absentCount = remember(filteredStudents, selectedDay) {
        filteredStudents.count { it.statusFor(selectedDay) == AttendanceStatus.ABSENT }
    }
    val markedCount = presentCount + absentCount
    val ratePercent = if (markedCount > 0) ((presentCount * 100f) / markedCount).toInt() else 0

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item(key = "stats_strip") {
                StatsSummaryStrip(
                    presentCount = presentCount,
                    absentCount = absentCount,
                    ratePercent = ratePercent,
                    markedCount = markedCount,
                    totalFiltered = filteredStudents.size
                )
            }

            item(key = "filters") {
                FilterControlsSection(
                    classes = availableClasses,
                    selectedClass = selectedClass,
                    searchQuery = searchQuery,
                    isCompact = isCompact,
                    onSelectClass = onSelectClass,
                    onSearchChange = onSearchChange
                )
            }

            item(key = "day_pills") {
                DaySelectorStrip(
                    selectedDay = selectedDay,
                    onSelectDay = onSelectDay
                )
            }

            item(key = "bulk_bar") {
                BulkActionBar(
                    showingCount = filteredStudents.size,
                    isBusy = isBusy,
                    onAllPresent = { onMarkFiltered(filteredStudents, AttendanceStatus.PRESENT) },
                    onAllAbsent = { onMarkFiltered(filteredStudents, AttendanceStatus.ABSENT) }
                )
            }

            if (filteredStudents.isEmpty()) {
                item(key = "empty_state") {
                    EmptyFilterCard(
                        onResetFilters = {
                            onSelectClass(DefaultRosterData.ALL_CLASSES)
                            onSearchChange("")
                        }
                    )
                }
            } else {
                items(
                    items = filteredStudents,
                    key = { it.id.ifBlank { "${it.slNo}_${it.regNo}" } }
                ) { student ->
                    StudentAttendanceCard(
                        student = student,
                        selectedDay = selectedDay,
                        onToggleStatus = { status -> onToggleStatus(student, status) },
                        onRequestDelete = { studentToDelete = student },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_student_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.cd_add_student)
            )
        }
    }

    if (showAddDialog) {
        val nextSl = (allStudents.maxOfOrNull { it.slNo } ?: 0L) + 1L
        val defaultClass = if (selectedClass != DefaultRosterData.ALL_CLASSES) {
            selectedClass
        } else {
            DefaultRosterData.CLASSES.first()
        }
        AddStudentDialog(
            suggestedSlNo = nextSl.toString(),
            defaultClass = defaultClass,
            availableClasses = availableClasses.filter { it != DefaultRosterData.ALL_CLASSES },
            onDismiss = { showAddDialog = false },
            onConfirm = { sl, reg, name, cls ->
                onAddStudent(sl, reg, name, cls)
                showAddDialog = false
            }
        )
    }

    studentToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { studentToDelete = null },
            title = { Text(stringResource(R.string.delete_student_title)) },
            text = {
                Text(stringResource(R.string.delete_student_message, target.name, target.regNo))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteStudent(target)
                        studentToDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { studentToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun StatsSummaryStrip(
    presentCount: Int,
    absentCount: Int,
    ratePercent: Int,
    markedCount: Int,
    totalFiltered: Int
) {
    val attendanceColors = LocalAttendanceColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = if (markedCount > 0) presentCount.toFloat() / markedCount.toFloat() else 0f,
        animationSpec = spring(),
        label = "attendance_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                value = presentCount.toString(),
                label = stringResource(R.string.stat_present),
                valueColor = attendanceColors.present,
                containerColor = attendanceColors.presentContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = absentCount.toString(),
                label = stringResource(R.string.stat_absent),
                valueColor = attendanceColors.absent,
                containerColor = attendanceColors.absentContainer.copy(alpha = 0.5f),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = "$ratePercent%",
                label = stringResource(R.string.stat_rate),
                valueColor = MaterialTheme.colorScheme.primary,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(visible = totalFiltered > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = attendanceColors.present,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "$markedCount/$totalFiltered marked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    valueColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .background(containerColor.copy(alpha = 0.35f))
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = valueColor,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterControlsSection(
    classes: List<String>,
    selectedClass: String,
    searchQuery: String,
    isCompact: Boolean,
    onSelectClass: (String) -> Unit,
    onSearchChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val classDropdown: @Composable (Modifier) -> Unit = { mod ->
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = mod
        ) {
            OutlinedTextField(
                value = selectedClass,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(stringResource(R.string.filter_class_label)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("class_filter_dropdown")
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                classes.forEach { cls ->
                    DropdownMenuItem(
                        text = { Text(cls, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = {
                            onSelectClass(cls)
                            expanded = false
                        }
                    )
                }
            }
        }
    }

    val searchField: @Composable (Modifier) -> Unit = { mod ->
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.cd_clear_search)
                        )
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = mod
                .fillMaxWidth()
                .testTag("student_search_input")
        )
    }

    if (isCompact) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            classDropdown(Modifier)
            searchField(Modifier)
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            classDropdown(Modifier.weight(1f))
            searchField(Modifier.weight(1f))
        }
    }
}

@Composable
private fun DaySelectorStrip(
    selectedDay: DayOfWeekKey,
    onSelectDay: (DayOfWeekKey) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(DayOfWeekKey.entries) { day ->
            val selected = day == selectedDay
            FilterChip(
                selected = selected,
                onClick = { onSelectDay(day) },
                label = {
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("day_pill_${day.fieldName}")
            )
        }
    }
}

@Composable
private fun BulkActionBar(
    showingCount: Int,
    isBusy: Boolean,
    onAllPresent: () -> Unit,
    onAllAbsent: () -> Unit
) {
    val attendanceColors = LocalAttendanceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Showing $showingCount students",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = { if (!isBusy && showingCount > 0) onAllPresent() },
                enabled = !isBusy && showingCount > 0,
                shape = RoundedCornerShape(10.dp),
                color = attendanceColors.presentContainer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("bulk_present_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_all_present),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = attendanceColors.present,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Surface(
                onClick = { if (!isBusy && showingCount > 0) onAllAbsent() },
                enabled = !isBusy && showingCount > 0,
                shape = RoundedCornerShape(10.dp),
                color = attendanceColors.absentContainer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("bulk_absent_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_all_absent),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = attendanceColors.absent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun StudentAttendanceCard(
    student: StudentAttendance,
    selectedDay: DayOfWeekKey,
    onToggleStatus: (AttendanceStatus) -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val attendanceColors = LocalAttendanceColors.current
    val currentStatus = student.statusFor(selectedDay)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = when (currentStatus) {
                AttendanceStatus.PRESENT -> attendanceColors.present.copy(alpha = 0.35f)
                AttendanceStatus.ABSENT -> attendanceColors.absent.copy(alpha = 0.35f)
                AttendanceStatus.UNMARKED -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "#${student.slNo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = student.regNo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = student.className,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Weekly mini dots (Sun-Sat)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DayOfWeekKey.entries.forEach { day ->
                        val st = student.statusFor(day)
                        val dotColor = when (st) {
                            AttendanceStatus.PRESENT -> attendanceColors.present
                            AttendanceStatus.ABSENT -> attendanceColors.absent
                            AttendanceStatus.UNMARKED -> MaterialTheme.colorScheme.outlineVariant
                        }
                        Box(
                            modifier = Modifier
                                .size(if (day == selectedDay) 9.dp else 7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .then(
                                    if (day == selectedDay) {
                                        Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "P:${student.presentCount()} A:${student.absentCount()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceToggleButton(
                    label = "P",
                    isSelected = currentStatus == AttendanceStatus.PRESENT,
                    activeColor = attendanceColors.present,
                    onClick = { onToggleStatus(AttendanceStatus.PRESENT) },
                    modifier = Modifier.testTag("btn_present_${student.slNo}")
                )
                AttendanceToggleButton(
                    label = "A",
                    isSelected = currentStatus == AttendanceStatus.ABSENT,
                    activeColor = attendanceColors.absent,
                    onClick = { onToggleStatus(AttendanceStatus.ABSENT) },
                    modifier = Modifier.testTag("btn_absent_${student.slNo}")
                )
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_student),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceToggleButton(
    label: String,
    isSelected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        animationSpec = spring(),
        label = "att_btn_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(),
        label = "att_btn_fg"
    )
    val borderColor = if (isSelected) activeColor else MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected && label == "P") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Present",
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentColor
                )
            }
        } else if (isSelected && label == "A") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Absent",
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentColor
                )
            }
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
private fun EmptyFilterCard(onResetFilters: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PeopleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.empty_filtered_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.empty_filtered_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(onClick = onResetFilters) {
                Text("Reset Filters")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStudentDialog(
    suggestedSlNo: String,
    defaultClass: String,
    availableClasses: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit
) {
    var slNo by remember { mutableStateOf(suggestedSlNo) }
    var regNo by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var className by remember { mutableStateOf(defaultClass) }
    var classMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_student_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = slNo,
                    onValueChange = { slNo = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.add_student_sl)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = regNo,
                    onValueChange = { regNo = it },
                    label = { Text(stringResource(R.string.add_student_reg)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.add_student_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = classMenuExpanded,
                    onExpandedChange = { classMenuExpanded = !classMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = className,
                        onValueChange = { className = it },
                        label = { Text(stringResource(R.string.add_student_class)) },
                        singleLine = true,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = classMenuExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = classMenuExpanded,
                        onDismissRequest = { classMenuExpanded = false }
                    ) {
                        availableClasses.forEach { cls ->
                            DropdownMenuItem(
                                text = { Text(cls) },
                                onClick = {
                                    className = cls
                                    classMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(slNo, regNo, name, className) },
                enabled = slNo.isNotBlank() && regNo.isNotBlank() && name.isNotBlank() && className.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

package com.example.feature.business.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddModerator
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessInvitation
import com.example.feature.business.domain.BusinessMember
import com.example.feature.business.domain.BusinessRole
import com.example.feature.business.domain.UpdateMemberInput

fun LazyListScope.businessMembersTabItems(
    state: BusinessTeamRbacUiState,
    onEditMember: (BusinessMember) -> Unit,
    onRemoveRole: (BusinessMember) -> Unit,
    onRemoveMember: (BusinessMember) -> Unit,
) {
    if (state.isLoading) {
        item { ScmListSkeleton(itemCount = 3) }
        return
    }
    if (state.members.isEmpty()) {
        item {
            ScmEmptyStateCard(
                icon = Icons.Rounded.Group,
                title = stringResource(R.string.members_empty_title),
                description = stringResource(R.string.members_empty_body),
            )
        }
        return
    }

    items(state.members, key = { "member_${it.id}" }) { member ->
        ScmSurfaceCard(modifier = Modifier.testTag("member_card_${member.id}")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (member.email.isNotBlank()) {
                        Text(
                            text = member.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScmStatusChip(
                            label = member.roleName,
                            tone = if (member.isOwner) StatusTone.PRIMARY else StatusTone.NEUTRAL,
                        )
                        ScmStatusChip(
                            label = member.status,
                            tone = if (member.status.equals("active", true)) StatusTone.SUCCESS else StatusTone.WARNING,
                        )
                    }
                }
                if (!member.isOwner) {
                    Row {
                        IconButton(
                            onClick = { onEditMember(member) },
                            modifier = Modifier.testTag("member_edit_${member.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit_member),
                            )
                        }
                        IconButton(
                            onClick = { onRemoveMember(member) },
                            modifier = Modifier.testTag("member_delete_${member.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_remove_member),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            if (!member.isOwner && !member.roleId.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { onRemoveRole(member) },
                    modifier = Modifier.testTag("member_remove_role_${member.id}"),
                ) {
                    Text(text = stringResource(R.string.action_clear_member_role))
                }
            }
        }
    }
}

fun LazyListScope.businessInvitationsTabItems(
    state: BusinessTeamRbacUiState,
    onOpenInviteDialog: () -> Unit,
    onOpenAcceptDialog: () -> Unit,
    onCancelInvitation: (BusinessInvitation) -> Unit,
) {
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScmPrimaryButton(
                text = stringResource(R.string.action_invite_member),
                leadingIcon = Icons.Rounded.PersonAdd,
                onClick = onOpenInviteDialog,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_invite_member_button"),
            )
            ScmSecondaryButton(
                text = stringResource(R.string.action_accept_invite),
                leadingIcon = Icons.Rounded.MarkEmailRead,
                onClick = onOpenAcceptDialog,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_accept_invite_button"),
            )
        }
    }

    if (state.isLoading) {
        item { ScmListSkeleton(itemCount = 3) }
        return
    }
    if (state.invitations.isEmpty()) {
        item {
            ScmEmptyStateCard(
                icon = Icons.Rounded.MailOutline,
                title = stringResource(R.string.invitations_empty_title),
                description = stringResource(R.string.invitations_empty_body),
                actionLabel = stringResource(R.string.action_invite_member),
                onActionClick = onOpenInviteDialog,
            )
        }
        return
    }

    items(state.invitations, key = { "invite_${it.id}" }) { invite ->
        ScmSurfaceCard(modifier = Modifier.testTag("invitation_card_${invite.id}")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = invite.email,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = listOf(invite.roleName, invite.expiresAt)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ScmStatusChip(
                    label = invite.status,
                    tone = if (invite.status.equals("pending", true)) StatusTone.WARNING else StatusTone.SUCCESS,
                )
                IconButton(
                    onClick = { onCancelInvitation(invite) },
                    modifier = Modifier.testTag("invitation_cancel_${invite.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_cancel_invitation),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.businessRolesTabItems(
    state: BusinessTeamRbacUiState,
    onCreateRole: () -> Unit,
    onSyncTemplates: () -> Unit,
    onEditRole: (BusinessRole) -> Unit,
    onDeleteRole: (BusinessRole) -> Unit,
) {
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScmPrimaryButton(
                text = stringResource(R.string.action_create_role),
                leadingIcon = Icons.Rounded.AddModerator,
                onClick = onCreateRole,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .weight(1f)
                    .testTag("create_role_button"),
            )
            ScmSecondaryButton(
                text = stringResource(R.string.action_sync_templates),
                leadingIcon = Icons.Rounded.Sync,
                onClick = onSyncTemplates,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sync_role_templates_button"),
            )
        }
    }

    item {
        ScmSurfaceCard {
            ScmSectionHeader(
                title = stringResource(R.string.rbac_effective_permissions_title),
            )
            Text(
                text = state.activeRoleName ?: stringResource(R.string.rbac_effective_permissions_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val grants = state.activePermissions.ifEmpty { setOf("read-only") }
                grants.take(12).forEach { perm ->
                    ScmStatusChip(
                        label = perm,
                        tone = if (perm == "*") StatusTone.SUCCESS else StatusTone.PRIMARY,
                    )
                }
            }
        }
    }

    if (state.isLoading) {
        item { ScmListSkeleton(itemCount = 3) }
        return
    }
    if (state.roles.isEmpty()) {
        item {
            ScmEmptyStateCard(
                icon = Icons.Rounded.Security,
                title = stringResource(R.string.roles_empty_title),
                description = stringResource(R.string.roles_empty_body),
                actionLabel = stringResource(R.string.action_sync_templates),
                onActionClick = onSyncTemplates,
            )
        }
        return
    }

    items(state.roles, key = { "role_${it.id}" }) { role ->
        ScmSurfaceCard(modifier = Modifier.testTag("role_card_${role.id}")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = role.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${role.permissions.size} permissions · ${role.membersCount} members",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!role.isSystem) {
                    Row {
                        IconButton(
                            onClick = { onEditRole(role) },
                            modifier = Modifier.testTag("role_edit_${role.id}"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit_role))
                        }
                        IconButton(
                            onClick = { onDeleteRole(role) },
                            modifier = Modifier.testTag("role_delete_${role.id}"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete_role),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                } else {
                    ScmStatusChip(label = "System", tone = StatusTone.NEUTRAL)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InviteMemberDialog(
    roles: List<BusinessRole>,
    onDismiss: () -> Unit,
    onInvite: (email: String, roleId: Long) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var selectedRoleId by remember(roles) { mutableStateOf(roles.firstOrNull()?.id?.toLongOrNull() ?: 1L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_invite_member)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScmTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = stringResource(R.string.auth_email_label),
                    modifier = Modifier.testTag("invite_email_input"),
                )
                if (roles.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.field_select_role),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        roles.forEach { role ->
                            val roleLong = role.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedRoleId == roleLong,
                                onClick = { selectedRoleId = roleLong },
                                label = { Text(role.name) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_send_invite),
                enabled = email.contains("@") && email.contains("."),
                onClick = { onInvite(email.trim(), selectedRoleId) },
                modifier = Modifier.testTag("invite_submit_button"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditMemberDialog(
    member: BusinessMember,
    roles: List<BusinessRole>,
    branches: List<BranchSummary>,
    onDismiss: () -> Unit,
    onSave: (UpdateMemberInput) -> Unit,
) {
    var selectedRoleId by remember(member) { mutableStateOf(member.roleId?.toLongOrNull()) }
    var status by remember(member) { mutableStateOf(member.status.ifBlank { "active" }) }
    var selectedBranchIds by remember(member) {
        mutableStateOf(member.branchIds.mapNotNull { it.toLongOrNull() }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(member.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (roles.isNotEmpty()) {
                    Text(stringResource(R.string.field_select_role), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        roles.forEach { role ->
                            val idLong = role.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedRoleId == idLong,
                                onClick = { selectedRoleId = idLong },
                                label = { Text(role.name) },
                            )
                        }
                    }
                }
                Text("Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("active", "inactive").forEach { opt ->
                        FilterChip(
                            selected = status.equals(opt, ignoreCase = true),
                            onClick = { status = opt },
                            label = { Text(opt.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                if (branches.isNotEmpty()) {
                    Text(stringResource(R.string.branch_select_prompt), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        branches.forEach { branch ->
                            val idLong = branch.id.toLongOrNull() ?: return@forEach
                            val checked = idLong in selectedBranchIds
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    selectedBranchIds = if (checked) selectedBranchIds - idLong else selectedBranchIds + idLong
                                },
                                label = { Text(branch.name) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    onSave(
                        UpdateMemberInput(
                            roleId = selectedRoleId,
                            status = status,
                            branchIds = selectedBranchIds.toList(),
                        ),
                    )
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
fun RoleEditorDialog(
    initial: BusinessRole?,
    onDismiss: () -> Unit,
    onSave: (name: String, permissions: List<String>) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var permissionsCsv by remember(initial) {
        mutableStateOf(initial?.permissions?.joinToString(", ").orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) {
                    stringResource(R.string.action_create_role)
                } else {
                    stringResource(R.string.action_edit_role)
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScmTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.field_role_name),
                    modifier = Modifier.testTag("role_name_input"),
                )
                ScmTextField(
                    value = permissionsCsv,
                    onValueChange = { permissionsCsv = it },
                    label = stringResource(R.string.field_role_permissions),
                    singleLine = false,
                    modifier = Modifier.testTag("role_permissions_input"),
                )
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = name.isNotBlank(),
                onClick = {
                    val parsed = permissionsCsv
                        .split(",", "\n")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    onSave(name.trim(), parsed)
                },
                modifier = Modifier.testTag("role_save_button"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

import { BuildNowModalProps } from '../../../routes/Modals/BuildNowModal';
import { ConfigurationGroup, ConfigurationValue } from '../configuration/types';
import { ConfirmationModalProps } from '../../../routes/Modals/ConfirmationModal';
import { ConfirmationWithActionModalProps } from '../../../routes/Modals/ConfirmationWithActionModal';
import {
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
} from '../configuration';
import {
  CREATE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_FULFILLED,
} from '../docker';
import {
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_USER_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_USER_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_USER_GROUP_FULFILLED,
} from '../permissions';
import {
  CREATE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_FULFILLED,
} from '../triggers';
import {
  CREATE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_FULFILLED,
} from '../vault';
import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { Credential } from '../vault/types';
import {
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CONFIG_FULFILLED,
  DELETE_SERVICE_FULFILLED,
  DELETE_TYPE_FULFILLED,
} from '../signing';
import { CREATE_JOB_FULFILLED, DELETE_JOB_FULFILLED, UPDATE_JOB_FULFILLED } from '../jobs';
import {
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVER_FULFILLED,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVER_FULFILLED,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVER_FULFILLED,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVER_FULFILLED,
} from '../servers';
import { DISABLE_PRODUCT_FULFILLED } from '../product';
import { DockerImage } from '../docker/types';
import { EditBuildConfigurationValueGroupsModalProps } from '../../../routes/Modals/EditBuildConfigurationValueGroupsModal';
import { EditPermissionGroupItemsProps } from '../../../routes/Admin/Permissions/EditPermissionGroupItems';
import { Job } from '../jobs/types';
import { MilestoneActionsModalProps } from '../../../routes/Modals/MilestoneActionsModal';
import { ModalState } from './types';
import { Notification } from '../notifications/types';
import { PermissionGroup } from '../permissions/types';
import { PopupModalProps } from '../../../routes/Modals/PopupModal';
import { QwietAiScan } from '../build/types';
import { ServerLogsModalProps } from '../../../routes/Modals/ServerLogsModal';
import { TestSuiteModalProps } from '../../../routes/Modals/TestSuiteModal';
import { UPDATE_NOTIFICATION_FULFILLED } from '../notifications';

export const initialState: ModalState = {};

export const modalsSlice = createSlice({
  name: 'modals',
  initialState,
  reducers: {
    SHOW_BUILD_NOW_MODAL: (state, action: PayloadAction<BuildNowModalProps>) => {
      state.buildNow = action.payload;
    },
    SHOW_CONFIRMATION_MODAL: (state, action: PayloadAction<ConfirmationModalProps>) => {
      state.confirmation = action.payload;
    },
    SHOW_CONFIRMATION_WITH_ACTION_MODAL: (
      state,
      action: PayloadAction<ConfirmationWithActionModalProps>,
    ) => {
      state.confirmationWithAction = action.payload;
    },
    SHOW_CONSOLE_MODAL: state => {
      state.console = true;
    },
    SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL: (
      state,
      action: PayloadAction<ConfigurationGroup | undefined>,
    ) => {
      state.editBuildConfigurationGroup = { operation: action.payload ? 'edit' : 'create' };
    },
    SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL: (
      state,
      action: PayloadAction<EditBuildConfigurationValueGroupsModalProps>,
    ) => {
      state.editBuildConfigurationValueGroups = action.payload;
    },
    SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL: (
      state,
      action: PayloadAction<ConfigurationValue | undefined>,
    ) => {
      state.editBuildConfigurationValue = { operation: action.payload ? 'edit' : 'create' };
    },
    SHOW_EDIT_CREDENTIAL_MODAL: (state, action: PayloadAction<Credential | undefined>) => {
      state.editCredential = {
        operation: !action.payload || !action.payload?.Available ? 'create' : 'edit',
      };
    },
    SHOW_EDIT_DOCKER_IMAGE_MODAL: (
      state,
      action: PayloadAction<{ image?: DockerImage; product: string; productId: number }>,
    ) => {
      state.editDockerImage = { operation: action.payload.image ? 'edit' : 'create' };
    },
    SHOW_EDIT_FILES_WHITELIST_MODAL: state => {
      state.editFileWhitelist = { operation: 'edit' };
    },
    SHOW_EDIT_JOB_MODAL: (state, action: PayloadAction<Job | undefined>) => {
      state.editJob = { operation: action.payload ? 'edit' : 'create' };
    },
    SHOW_EDIT_NOTIFICATION_MODAL: (state, action: PayloadAction<Notification>) => {
      state.editNotification = action.payload.Name;
    },
    SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL: (
      state,
      action: PayloadAction<EditPermissionGroupItemsProps>,
    ) => {
      state.editPermissionGroupItems = action.payload;
    },
    SHOW_EDIT_PERMISSION_GROUP_MODAL: (
      state,
      action: PayloadAction<PermissionGroup<any, any> | undefined>,
    ) => {
      state.editPermissionGroup = { operation: action.payload ? 'edit' : 'create' };
    },
    SHOW_EDIT_TRIGGER_MODAL: (state, action: PayloadAction<number | undefined>) => {
      state.editTrigger = { operation: action.payload ? 'edit' : 'create' };
    },
    SHOW_MILESTONE_ACTIONS_MODAL: (state, action: PayloadAction<MilestoneActionsModalProps>) => {
      state.milestoneActions = action.payload;
    },
    SHOW_POPUP_MODAL: (state, action: PayloadAction<PopupModalProps>) => {
      state.popup = action.payload;
    },
    SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL: state => {
      state.productServerLimitChart = true;
    },
    SHOW_PRODUCT_SERVER_LOGS_MODAL: (state, action: PayloadAction<ServerLogsModalProps>) => {
      state.productServerLogs = action.payload;
    },
    SHOW_PROVISION_SERVERS_MODAL: state => {
      state.provisionServers = true;
    },
    SHOW_QWIETAI_MODAL: (state, action: PayloadAction<QwietAiScan<null>[]>) => {
      state.qwietAi = action.payload;
    },
    SHOW_SERVER_SCRIPTS_MODAL: state => {
      state.serverScripts = true;
    },
    SHOW_TEST_SUITE_DETAILS_MODAL: (state, action: PayloadAction<TestSuiteModalProps>) => {
      state.testSuite = action.payload;
    },
    SHOW_WEBHOOK_URL_MODAL: (state, _: PayloadAction<number>) => {
      state.webhookUrl = true;
    },
    HIDE_MODAL: () => initialState,
  },
  extraReducers: builder => {
    // hide modal when any of the below actions are matched
    builder.addCase(DISABLE_PRODUCT_FULFILLED, () => initialState);
    builder.addCase(DESTROY_SERVER_FULFILLED, () => initialState);
    builder.addCase(DESTROY_SERVERS_FULFILLED, () => initialState);
    builder.addCase(PROVISION_SERVER_FULFILLED, () => initialState);
    builder.addCase(PROVISION_SERVERS_FULFILLED, () => initialState);
    builder.addCase(REBOOT_SERVER_FULFILLED, () => initialState);
    builder.addCase(REBOOT_SERVERS_FULFILLED, () => initialState);
    builder.addCase(RECONFIGURE_SERVER_FULFILLED, () => initialState);
    builder.addCase(RECONFIGURE_SERVERS_FULFILLED, () => initialState);
    builder.addCase(CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED, () => initialState);
    builder.addCase(UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED, () => initialState);
    builder.addCase(DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED, () => initialState);
    builder.addCase(CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED, () => initialState);
    builder.addCase(UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED, () => initialState);
    builder.addCase(DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED, () => initialState);
    builder.addCase(REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED, (_, action) => {
      if (action.payload.CloseModal) {
        return initialState;
      }
    });
    builder.addCase(CREATE_CREDENTIAL_FULFILLED, () => initialState);
    builder.addCase(UPDATE_CREDENTIAL_FULFILLED, () => initialState);
    builder.addCase(DELETE_CREDENTIAL_FULFILLED, () => initialState);
    builder.addCase(CREATE_JOB_FULFILLED, () => initialState);
    builder.addCase(UPDATE_JOB_FULFILLED, () => initialState);
    builder.addCase(DELETE_JOB_FULFILLED, () => initialState);
    builder.addCase(CREATE_USER_GROUP_FULFILLED, () => initialState);
    builder.addCase(CREATE_PRODUCT_GROUP_FULFILLED, () => initialState);
    builder.addCase(DELETE_USER_GROUP_FULFILLED, () => initialState);
    builder.addCase(DELETE_PRODUCT_GROUP_FULFILLED, () => initialState);
    builder.addCase(EDIT_USER_GROUP_FULFILLED, () => initialState);
    builder.addCase(EDIT_PRODUCT_GROUP_FULFILLED, () => initialState);
    builder.addCase(CREATE_DOCKER_IMAGE_FULFILLED, () => initialState);
    builder.addCase(DELETE_DOCKER_IMAGE_FULFILLED, () => initialState);
    builder.addCase(UPDATE_DOCKER_IMAGE_FULFILLED, () => initialState);
    builder.addCase(CREATE_TRIGGER_FULFILLED, () => initialState);
    builder.addCase(DELETE_TRIGGER_FULFILLED, () => initialState);
    builder.addCase(UPDATE_TRIGGER_FULFILLED, () => initialState);
    builder.addCase(DELETE_CERTIFICATE_FULFILLED, () => initialState);
    builder.addCase(DELETE_CONFIG_FULFILLED, () => initialState);
    builder.addCase(DELETE_SERVICE_FULFILLED, () => initialState);
    builder.addCase(DELETE_TYPE_FULFILLED, () => initialState);
    builder.addCase(UPDATE_NOTIFICATION_FULFILLED, () => initialState);
  },
});

export const {
  HIDE_MODAL,
  SHOW_BUILD_NOW_MODAL,
  SHOW_CONFIRMATION_MODAL,
  SHOW_CONFIRMATION_WITH_ACTION_MODAL,
  SHOW_CONSOLE_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL,
  SHOW_EDIT_CREDENTIAL_MODAL,
  SHOW_EDIT_DOCKER_IMAGE_MODAL,
  SHOW_EDIT_FILES_WHITELIST_MODAL,
  SHOW_EDIT_JOB_MODAL,
  SHOW_EDIT_NOTIFICATION_MODAL,
  SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL,
  SHOW_EDIT_PERMISSION_GROUP_MODAL,
  SHOW_EDIT_TRIGGER_MODAL,
  SHOW_MILESTONE_ACTIONS_MODAL,
  SHOW_POPUP_MODAL,
  SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL,
  SHOW_PRODUCT_SERVER_LOGS_MODAL,
  SHOW_PROVISION_SERVERS_MODAL,
  SHOW_QWIETAI_MODAL,
  SHOW_SERVER_SCRIPTS_MODAL,
  SHOW_TEST_SUITE_DETAILS_MODAL,
  SHOW_WEBHOOK_URL_MODAL,
} = modalsSlice.actions;

export default modalsSlice.reducer;

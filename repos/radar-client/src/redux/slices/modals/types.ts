import { BuildNowModalProps } from '../../../routes/Modals/BuildNowModal';
import { ConfirmationModalProps } from '../../../routes/Modals/ConfirmationModal';
import { ConfirmationWithActionModalProps } from '../../../routes/Modals/ConfirmationWithActionModal';
import { EditBuildConfigurationValueGroupsModalProps } from '../../../routes/Modals/EditBuildConfigurationValueGroupsModal';
import { EditModalProps } from '../../../routes/Modals/types';
import { EditPermissionGroupItemsProps } from '../../../routes/Admin/Permissions/EditPermissionGroupItems';
import { MilestoneActionsModalProps } from '../../../routes/Modals/MilestoneActionsModal';
import { PopupModalProps } from '../../../routes/Modals/PopupModal';
import { QwietAiScan } from '../build/types';
import { ServerLogsModalProps } from '../../../routes/Modals/ServerLogsModal';
import { TestSuiteModalProps } from '../../../routes/Modals/TestSuiteModal';

/**
 * All the props for all the modals
 * are stored in this type
 */
export type ModalState = {
  buildNow?: BuildNowModalProps;
  confirmation?: ConfirmationModalProps;
  confirmationWithAction?: ConfirmationWithActionModalProps;
  console?: true;
  editBuildConfigurationGroup?: EditModalProps;
  editBuildConfigurationValue?: EditModalProps;
  editBuildConfigurationValueGroups?: EditBuildConfigurationValueGroupsModalProps;
  editCredential?: EditModalProps;
  editDockerImage?: EditModalProps;
  editFileWhitelist?: EditModalProps;
  editJob?: EditModalProps;
  editNotification?: string;
  editPermissionGroup?: EditModalProps;
  editPermissionGroupItems?: EditPermissionGroupItemsProps;
  editTrigger?: EditModalProps;
  milestoneActions?: MilestoneActionsModalProps;
  popup?: PopupModalProps;
  productServerLimitChart?: true;
  productServerLogs?: ServerLogsModalProps;
  provisionServers?: true;
  qwietAi?: QwietAiScan<null>[];
  serverScripts?: true;
  testSuite?: TestSuiteModalProps;
  webhookUrl?: true;
};

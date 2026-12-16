import { BuildNowModal } from './BuildNowModal';
import { ConfirmationModal } from './ConfirmationModal';
import { ConfirmationWithActionModal } from './ConfirmationWithActionModal';
import { ConsoleModal } from './ConsoleModal';
import { EditBuildConfigurationGroupModal } from './EditBuildConfigurationGroupModal';
import { EditBuildConfigurationValueGroupsModal } from './EditBuildConfigurationValueGroupsModal';
import { EditBuildConfigurationValueModal } from './EditBuildConfigurationValueModal';
import { EditCredentialModal } from './EditCredentialModal';
import { EditDockerImageModal } from './EditDockerImageModal';
import { EditWhitelistingExclusionsModal } from './EditFilesToWhitelistModal';
import { EditJobModal } from './EditJobModal';
import { EditNotificationModal } from './EditNotificationModal';
import { EditPermissionGroupItemsModal } from './EditPermissionGroupItemsModal';
import { EditPermissionGroupModal } from './EditPermissionGroupModal';
import { EditTriggerModal } from './EditTriggerModal';
import { MilestoneActionsModal } from './MilestoneActionsModal';
import { PopupModal } from './PopupModal';
import { ProductServerLimitChartModal } from './ProductServerLimitChartModal';
import { ProvisionServersModal } from './ProvisionServersModal';
import { QwietAiScansModal } from './QwietAiScansModal';
import { ServerLogsModal } from './ServerLogsModal';
import { ServerScriptsModal } from './ServerScriptsModal';
import { TestSuiteModal } from './TestSuiteModal';
import { WebhookUrlModal } from './WebhookUrlModal';

export const ModalRoot = () => (
  <>
    <BuildNowModal />
    <ConfirmationModal />
    <ConfirmationWithActionModal />
    <ConsoleModal />
    <EditBuildConfigurationGroupModal />
    <EditBuildConfigurationValueGroupsModal />
    <EditBuildConfigurationValueModal />
    <EditCredentialModal />
    <EditDockerImageModal />
    <EditWhitelistingExclusionsModal />
    <EditJobModal />
    <EditNotificationModal />
    <EditPermissionGroupItemsModal />
    <EditPermissionGroupModal />
    <EditTriggerModal />
    <MilestoneActionsModal />
    <PopupModal />
    <ProductServerLimitChartModal />
    <ProvisionServersModal />
    <QwietAiScansModal />
    <ServerLogsModal />
    <ServerScriptsModal />
    <TestSuiteModal />
    <WebhookUrlModal />
  </>
);

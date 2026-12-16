import { ConfigurationValue } from '../../redux/slices/configuration/types';
import { Modal } from '../Common/Modal/Modal';
import { SelectGroupsList } from '../Admin/Configuration/SelectGroupsList';
import { useAppSelector } from '../../hooks/useSelector';

export type EditBuildConfigurationValueGroupsModalProps = {
  value: ConfigurationValue;
};

/**
 * This is a modal used to edit groups for build configuration values.
 */
export const EditBuildConfigurationValueGroupsModal = () => {
  const props = useAppSelector(state => state.modals.editBuildConfigurationValueGroups);
  if (!props) {
    return null;
  }
  return (
    <Modal
      disabled={state => state.buildConfiguration.managing}
      margin={0}
      title="Edit build configuration groups for value"
      width={640}
    >
      <SelectGroupsList value={props.value} />
    </Modal>
  );
};

import startCase from 'lodash/startCase';
import {
  CREATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP,
} from '../../redux/slices/configuration';
import { EditGroupForm } from '../Admin/Configuration/Forms/EditGroupForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitConfigurationForm } from '../Admin/Configuration/Forms/SubmitConfigurationForm';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * This is a modal used to edit build configuration groups.
 */
export const EditBuildConfigurationGroupModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.editBuildConfigurationGroup);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      dispatch(CREATE_BUILD_CONFIGURATION_GROUP());
    } else {
      dispatch(UPDATE_BUILD_CONFIGURATION_GROUP());
    }
  };
  return (
    <Modal
      disabled={state => state.buildConfiguration.managing}
      title={startCase(props.operation) + ' configuration group'}
      onSubmit={onSubmit}
      submit={<SubmitConfigurationForm />}
    >
      <EditGroupForm />
    </Modal>
  );
};

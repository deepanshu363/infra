import startCase from 'lodash/startCase';
import {
  CREATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE,
} from '../../redux/slices/configuration';
import { EditValueForm } from '../Admin/Configuration/Forms/EditValueForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitConfigurationForm } from '../Admin/Configuration/Forms/SubmitConfigurationForm';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * This is a modal used to edit build configuration values.
 */
export const EditBuildConfigurationValueModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.editBuildConfigurationValue);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      dispatch(CREATE_BUILD_CONFIGURATION_VALUE());
    } else {
      dispatch(UPDATE_BUILD_CONFIGURATION_VALUE());
    }
  };
  return (
    <Modal
      disabled={state => state.buildConfiguration.managing}
      title={startCase(props.operation) + ' configuration value'}
      onSubmit={onSubmit}
      submit={<SubmitConfigurationForm />}
    >
      <EditValueForm />
    </Modal>
  );
};

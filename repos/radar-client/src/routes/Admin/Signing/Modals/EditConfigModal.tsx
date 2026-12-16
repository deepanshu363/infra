import startCase from 'lodash/startCase';
import { CREATE_CONFIG_API } from '../../../../redux/epics/signing/createConfigEpic';
import { CREATE_CONFIG, UPDATE_CONFIG } from '../../../../redux/slices/signing';
import { EditConfigForm } from '../Forms/EditConfigForm';
import { FormEventHandler } from 'react';
import { Modal } from '../../../Common/Modal/Modal';
import { SubmitSigningForm } from '../Forms/SubmitSigningForm';
import { UPDATE_CONFIG_API } from '../../../../redux/epics/signing/updateConfigEpic';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const EditConfigModal = () => {
  const dispatch = useDispatch();
  const operation = useAppSelector(state => state.signing.configOperation);
  if (!operation) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (operation === 'create') {
      dispatch(CREATE_CONFIG());
    } else {
      dispatch(UPDATE_CONFIG());
    }
  };
  const api = operation === 'create' ? CREATE_CONFIG_API : UPDATE_CONFIG_API;
  return (
    <Modal
      title={startCase(operation) + ' signing config'}
      onSubmit={onSubmit}
      submit={<SubmitSigningForm api={api} />}
    >
      <EditConfigForm operation={operation} />
    </Modal>
  );
};

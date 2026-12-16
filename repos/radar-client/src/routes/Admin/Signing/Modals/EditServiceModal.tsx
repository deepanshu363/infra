import startCase from 'lodash/startCase';
import { CREATE_SERVICE_API } from '../../../../redux/epics/signing/createServiceEpic';
import { CREATE_SERVICE, UPDATE_SERVICE } from '../../../../redux/slices/signing';
import { EditServiceForm } from '../Forms/EditServiceForm';
import { FormEventHandler } from 'react';
import { Modal } from '../../../Common/Modal/Modal';
import { SubmitSigningForm } from '../Forms/SubmitSigningForm';
import { UPDATE_SERVICE_API } from '../../../../redux/epics/signing/updateServiceEpic';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const EditServiceModal = () => {
  const dispatch = useDispatch();
  const operation = useAppSelector(state => state.signing.serviceOperation);
  if (!operation) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (operation === 'create') {
      dispatch(CREATE_SERVICE());
    } else {
      dispatch(UPDATE_SERVICE());
    }
  };
  const api = operation === 'create' ? CREATE_SERVICE_API : UPDATE_SERVICE_API;
  return (
    <Modal
      title={startCase(operation) + ' signing service'}
      onSubmit={onSubmit}
      submit={<SubmitSigningForm api={api} />}
    >
      <EditServiceForm operation={operation} />
    </Modal>
  );
};

import startCase from 'lodash/startCase';
import { CREATE_CERTIFICATE_API } from '../../../../redux/epics/signing/createCertificateEpic';
import { CREATE_CERTIFICATE, UPDATE_CERTIFICATE } from '../../../../redux/slices/signing';
import { EditCertForm } from '../Forms/EditCertForm';
import { FormEventHandler } from 'react';
import { Modal } from '../../../Common/Modal/Modal';
import { SubmitSigningForm } from '../Forms/SubmitSigningForm';
import { UPDATE_CERTIFICATE_API } from '../../../../redux/epics/signing/updateCertificateEpic';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const EditCertModal = () => {
  const dispatch = useDispatch();
  const operation = useAppSelector(state => state.signing.certificateOperation);
  if (!operation) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (operation === 'create') {
      dispatch(CREATE_CERTIFICATE());
    } else {
      dispatch(UPDATE_CERTIFICATE());
    }
  };
  const api = operation === 'create' ? CREATE_CERTIFICATE_API : UPDATE_CERTIFICATE_API;
  return (
    <Modal
      title={startCase(operation) + ' signing certificate'}
      onSubmit={onSubmit}
      submit={<SubmitSigningForm api={api} />}
    >
      <EditCertForm operation={operation} />
    </Modal>
  );
};

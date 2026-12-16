import startCase from 'lodash/startCase';
import { CREATE_CREDENTIAL, UPDATE_CREDENTIAL } from '../../redux/slices/vault';
import { EditCredentialForm } from '../Product/Vault/Form/EditCredentialForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitCredentialForm } from '../Product/Vault/Form/SubmitCredentialForm';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * This is a modal used to edit credentials.
 */
export const EditCredentialModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.editCredential);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      dispatch(CREATE_CREDENTIAL());
    } else {
      dispatch(UPDATE_CREDENTIAL());
    }
  };
  return (
    <Modal
      disabled={state => state.buildConfiguration.managing}
      title={startCase(props.operation) + ' credential'}
      onSubmit={onSubmit}
      submit={<SubmitCredentialForm operation={props.operation} />}
    >
      <EditCredentialForm />
    </Modal>
  );
};

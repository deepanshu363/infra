import startCase from 'lodash/startCase';
import { CREATE_TYPE_API } from '../../../../redux/epics/signing/createTypeEpic';
import { CREATE_TYPE, UPDATE_TYPE } from '../../../../redux/slices/signing';
import { EditTypeForm } from '../Forms/EditTypeForm';
import { FormEventHandler } from 'react';
import { Modal } from '../../../Common/Modal/Modal';
import { SubmitSigningForm } from '../Forms/SubmitSigningForm';
import { UPDATE_TYPE_API } from '../../../../redux/epics/signing/updateTypeEpic';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const EditTypeModal = () => {
  const dispatch = useDispatch();
  const operation = useAppSelector(state => state.signing.typeOperation);
  if (!operation) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (operation === 'create') {
      dispatch(CREATE_TYPE());
    } else {
      dispatch(UPDATE_TYPE());
    }
  };
  const api = operation === 'create' ? CREATE_TYPE_API : UPDATE_TYPE_API;
  return (
    <Modal
      title={startCase(operation) + ' signing type'}
      onSubmit={onSubmit}
      submit={<SubmitSigningForm api={api} />}
    >
      <EditTypeForm operation={operation} />
    </Modal>
  );
};

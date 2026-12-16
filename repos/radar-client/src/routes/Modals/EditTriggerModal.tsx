import startCase from 'lodash/startCase';
import { CREATE_TRIGGER, UPDATE_TRIGGER } from '../../redux/slices/triggers';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitTriggerForm } from '../Product/Triggers/Form/SubmitTriggerForm';
import { TriggerForm } from '../Product/Triggers/Form/TriggerForm';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Modal dialog for editing triggers
 *
 * @param props The component props
 * @param props.operation `create` or `edit`
 */
export const EditTriggerModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.editTrigger);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      dispatch(CREATE_TRIGGER());
    } else {
      dispatch(UPDATE_TRIGGER());
    }
  };

  return (
    <Modal
      disabled={state => state.triggers.managing}
      onSubmit={onSubmit}
      submit={<SubmitTriggerForm operation={props.operation} />}
      title={startCase(props.operation) + ' trigger'}
      width={800}
    >
      <TriggerForm operation={props.operation} />
    </Modal>
  );
};

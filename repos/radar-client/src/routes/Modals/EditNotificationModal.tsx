import { EditNotificationForm } from '../Product/Notifications/EditNotificationForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitNotificationForm } from '../Product/Notifications/SubmitNotificationForm';
import { UPDATE_NOTIFICATION } from '../../redux/slices/notifications';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * This is a modal to create or edit docker images
 *
 * @param props The component props
 */
export const EditNotificationModal = () => {
  const dispatch = useDispatch();
  const notification = useAppSelector(state => state.modals.editNotification);
  if (!notification) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    dispatch(UPDATE_NOTIFICATION());
  };
  return (
    <Modal
      disabled={state => state.docker.managing}
      title={notification}
      onSubmit={onSubmit}
      submit={<SubmitNotificationForm />}
    >
      <EditNotificationForm />
    </Modal>
  );
};

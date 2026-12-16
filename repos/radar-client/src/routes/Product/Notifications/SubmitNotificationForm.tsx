import { ButtonWithLoading } from '../../Common/ButtonWithLoading';
import { IfAllowed } from '../../Auth/IfAllowed';
import { UPDATE_NOTIFICATION_API } from '../../../redux/epics/notifications/updateNotificationEpic';
import { useFormContext } from '../../Common/Form/hooks/useFormContext';

/**
 * Displays the `OK` button in the footer of the modal dialog for editing notifications
 *
 * @param props The component props
 */
export const SubmitNotificationForm = () => {
  const { requestSubmit } = useFormContext();
  return (
    <IfAllowed api={UPDATE_NOTIFICATION_API} productId={state => state.product.id}>
      <ButtonWithLoading
        id="ok"
        onClick={requestSubmit}
        disabled={state => state.notifications.managing}
      >
        OK
      </ButtonWithLoading>
    </IfAllowed>
  );
};

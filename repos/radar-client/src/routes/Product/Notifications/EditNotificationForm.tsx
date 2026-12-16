import { NoPermission } from '../../Auth/NoPermission';
import { ProxyForm } from '../../Common/Form/ProxyForm';
import { SET_NOTIFICATION_EMAILS } from '../../../redux/slices/notifications';
import { TextControl } from '../../Common/Form/TextControl';
import { UPDATE_NOTIFICATION_API } from '../../../redux/epics/notifications/updateNotificationEpic';
import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithLabel } from '../../Common/Form/WithLabel';

/**
 * Form for editing a notification in a modal
 *
 * @param props The component props
 */
export const EditNotificationForm = () => {
  const description = useAppSelector(state => state.notifications.notification?.Description ?? '');
  return (
    <ProxyForm disabled={state => state.notifications.managing}>
      <NoPermission
        item="this notification"
        apis={[UPDATE_NOTIFICATION_API]}
        productId={state => state.product.id}
        style={{ marginBottom: 15 }}
      />
      <Message variant="info">{description}</Message>
      <TextControl
        autoFocus
        maxLength={255}
        name="Emails"
        required={false}
        rows={6}
        selector={state => state.notifications.notification?.Email ?? ''}
        set={SET_NOTIFICATION_EMAILS}
      />
      <WithLabel>
        <small>The email addresses can be comma, space or newline separated.</small>
      </WithLabel>
    </ProxyForm>
  );
};

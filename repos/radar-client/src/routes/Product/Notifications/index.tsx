import { FETCH_NOTIFICATIONS } from '../../../redux/slices/notifications';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { Notification } from '../../../redux/slices/notifications/types';
import { SHOW_EDIT_NOTIFICATION_MODAL } from '../../../redux/slices/modals';
import { Truncate } from '../../Common/Truncate';
import { UPDATE_NOTIFICATION_API } from '../../../redux/epics/notifications/updateNotificationEpic';
import { useAppSelector } from '../../../hooks/useSelector';

export const Notifications = () => {
  const productId = useAppSelector(state => state.product.id);
  const action = (notification: Notification) => SHOW_EDIT_NOTIFICATION_MODAL(notification);
  return (
    <>
      <NoPermission
        item="notifications"
        apis={[UPDATE_NOTIFICATION_API]}
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<Notification>
        id="notifications"
        columns={builder =>
          builder.STRING({ field: 'Name', action }).STRING({
            field: 'Email',
            render: row => <Truncate>{row['Email']}</Truncate>,
            action,
          })
        }
        fetch={FETCH_NOTIFICATIONS(productId)}
        help={true}
        selectors={{
          data: state => state.notifications.notifications.data,
          error: state => state.notifications.notifications.error,
          fetching: state => state.notifications.notifications.fetching,
        }}
      />
    </>
  );
};

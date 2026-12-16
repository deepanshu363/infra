import { EditPermissionGroupItems } from '../Admin/Permissions/EditPermissionGroupItems';
import { Modal } from '../Common/Modal/Modal';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * This is a modal used to edit permission group items.
 */
export const EditPermissionGroupItemsModal = () => {
  const type = useAppSelector(state => state.permissions.type);
  const props = useAppSelector(state => state.modals.editPermissionGroupItems);
  if (!props) {
    return null;
  }
  return (
    <Modal
      disabled={state => state.permissions.managing}
      title={`Edit ${type.toLowerCase()} group ${props.item}`}
      width={910}
    >
      <EditPermissionGroupItems id={props.id} item={props.item} />
    </Modal>
  );
};

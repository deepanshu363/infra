import { Badge, Button } from 'react-bootstrap';
import { FaKey } from 'react-icons/fa';
import { useDispatch } from 'react-redux';
import { SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL } from '../../../../redux/slices/modals';
import { WithGroupProps } from './types';

export const EditPermissions = ({ group }: WithGroupProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      size="sm"
      variant="primary"
      title="Permissions"
      style={{ margin: '-5px 0', width: '100%', whiteSpace: 'nowrap' }}
      onClick={() =>
        dispatch(SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL({ item: 'permissions', id: group.id }))
      }
    >
      <FaKey />{' '}
      <Badge bg="light" text="dark">
        {group.permissions}
      </Badge>
    </Button>
  );
};

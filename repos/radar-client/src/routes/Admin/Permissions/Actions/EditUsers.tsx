import { Badge, Button } from 'react-bootstrap';
import { MdGroup } from 'react-icons/md';
import { useDispatch } from 'react-redux';
import { SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL } from '../../../../redux/slices/modals';
import { WithGroupProps } from './types';

export const EditUsers = ({ group }: WithGroupProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      size="sm"
      variant="primary"
      title="Users"
      style={{ margin: '-5px 0', width: '100%', whiteSpace: 'nowrap' }}
      onClick={() =>
        dispatch(SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL({ item: 'users', id: group.id }))
      }
    >
      <MdGroup />{' '}
      <Badge bg="light" text="dark">
        {group.users}
      </Badge>
    </Button>
  );
};

import { Button } from 'react-bootstrap';
import { DELETE_PRODUCT_GROUP, DELETE_USER_GROUP } from '../../../../redux/slices/permissions';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../redux/slices/modals';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithGroupProps } from './types';

export const Delete = ({ group }: WithGroupProps) => {
  const dispatch = useDispatch();
  const type = useAppSelector(state => state.permissions.type);
  if (group.restricted) {
    return null;
  }
  return (
    <Button
      aria-label="delete"
      variant="danger"
      size="sm"
      style={{ margin: -5 }}
      onClick={() =>
        dispatch(
          SHOW_CONFIRMATION_WITH_ACTION_MODAL({
            action: () => {
              if (type === 'User') {
                dispatch(DELETE_USER_GROUP(group.id));
              } else {
                dispatch(DELETE_PRODUCT_GROUP(group.id));
              }
            },
            loading: state => state.permissions.managing,
            message: (
              <>
                You are about to delete {type.toLowerCase()} group <code>{group.name}</code>
              </>
            ),
            title: `Delete ${type.toLowerCase()} permissions group`,
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};

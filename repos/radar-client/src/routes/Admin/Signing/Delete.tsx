import { AnyAction } from 'redux';
import { Button } from 'react-bootstrap';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type DeleteProps = {
  action: AnyAction;
  name: string;
  item: string;
};

export const Delete = ({ action, item, name }: DeleteProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      aria-label="delete"
      size="sm"
      style={{ margin: -5 }}
      variant="danger"
      onClick={() =>
        dispatch(
          SHOW_CONFIRMATION_WITH_ACTION_MODAL({
            action: () => dispatch(action),
            loading: state => state.signing.managing,
            message: (
              <>
                You are about to delete {item} <code>{name}</code>.
              </>
            ),
            title: `Delete ${item}`,
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};

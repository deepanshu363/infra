import { Button } from 'react-bootstrap';
import { DELETE_TRIGGER } from '../../../../redux/slices/triggers';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../redux/slices/modals';
import { Trigger } from '../../../../redux/slices/triggers/types';
import { useDispatch } from 'react-redux';

type WithTriggerProps = {
  trigger: Trigger;
};

/**
 * Button that shows the delete trigger confirmation modal
 */
export const Delete = ({ trigger }: WithTriggerProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      aria-label="delete"
      variant="danger"
      size="sm"
      style={{ margin: -5 }}
      onClick={() =>
        dispatch(
          SHOW_CONFIRMATION_WITH_ACTION_MODAL({
            action: () => dispatch(DELETE_TRIGGER(trigger)),
            loading: state => state.triggers.managing,
            message: (
              <>
                You are about to delete trigger <code>{trigger.Name}</code>.
              </>
            ),
            title: 'Delete trigger',
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};

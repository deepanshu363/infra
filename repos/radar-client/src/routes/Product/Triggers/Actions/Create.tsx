import { Button } from 'react-bootstrap';
import { MdAdd } from 'react-icons/md';
import { SHOW_EDIT_TRIGGER_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

/**
 * Button that shows the create trigger modal
 */
export const Create = () => {
  const dispatch = useDispatch();
  return (
    <Button
      variant="primary"
      style={{ marginRight: 7 }}
      onClick={() => dispatch(SHOW_EDIT_TRIGGER_MODAL())}
    >
      <MdAdd /> <span className="hidden-sm">New</span>
    </Button>
  );
};

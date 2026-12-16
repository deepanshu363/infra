import { Button } from 'react-bootstrap';
import { HIDE_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type CloseProps = {
  submit: boolean;
};

export const Close = ({ submit }: CloseProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      autoFocus={!submit}
      variant={submit ? 'secondary' : 'primary'}
      style={{ marginLeft: 5 }}
      onClick={() => dispatch(HIDE_MODAL())}
    >
      {submit ? 'Cancel' : 'Close'}
    </Button>
  );
};

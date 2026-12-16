import { Button } from 'react-bootstrap';
import { HIDE_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

export const Close = () => {
  const dispatch = useDispatch();
  return (
    <Button
      onClick={() => dispatch(HIDE_MODAL())}
      className="text-white bg-dark"
      style={{
        boxShadow: 'none',
        border: 0,
        fontSize: 20,
        fontWeight: 800,
        lineHeight: 0,
        outline: 'none',
        marginRight: -9,
      }}
    >
      &times;
    </Button>
  );
};

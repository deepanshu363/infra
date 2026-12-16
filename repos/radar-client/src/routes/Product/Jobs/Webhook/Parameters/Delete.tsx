import { Button, Col } from 'react-bootstrap';
import { MdDelete } from 'react-icons/md';
import { NameProps } from '../../../../../types/types';
import { REMOVE_PARAMETER } from '../../../../../redux/slices/webhook';
import { useDispatch } from 'react-redux';

export const Delete = ({ name }: NameProps) => {
  const dispatch = useDispatch();
  return (
    <Col xs={2}>
      <Button
        aria-label="remove"
        variant="danger"
        style={{ width: '100%' }}
        onClick={() => dispatch(REMOVE_PARAMETER(name))}
      >
        <MdDelete />
      </Button>
    </Col>
  );
};

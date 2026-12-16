import { Button, Col } from 'react-bootstrap';
import { MdDelete } from 'react-icons/md';
import { NameProps } from '../../../../../types/types';
import { REMOVE_TRIGGER_PARAMETER } from '../../../../../redux/slices/triggers';
import { useDispatch } from 'react-redux';

/**
 * Deletes a parameter from the list
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const Delete = ({ name }: NameProps) => {
  const dispatch = useDispatch();
  return (
    <Col xs={2}>
      <Button
        aria-label="remove"
        style={{ width: '100%' }}
        variant="danger"
        onClick={() => dispatch(REMOVE_TRIGGER_PARAMETER(name))}
      >
        <MdDelete />
      </Button>
    </Col>
  );
};

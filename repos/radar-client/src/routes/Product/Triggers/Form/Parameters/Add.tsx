import { ADD_TRIGGER_PARAMETER } from '../../../../../redux/slices/triggers';
import { arrayEqualByProp } from '../../../../../utilities/comparators';
import { Button, Col, Row } from 'react-bootstrap';
import { MdAddCircleOutline } from 'react-icons/md';
import { selectAvailableParameters } from '../../../../../redux/slices/triggers/helpers';
import { Spacer } from './Spacer';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays the `Add parameter` button if there are
 * some available parameters for the selected job
 */
export const Add = () => {
  const dispatch = useDispatch();
  const availableParameters = useAppSelector(selectAvailableParameters, arrayEqualByProp('name'));
  if (!availableParameters.length) {
    return null;
  }
  return (
    <>
      <Spacer />
      <Row>
        <Col xs={12}>
          <Button
            style={{ width: '100%' }}
            variant="primary"
            onClick={() => dispatch(ADD_TRIGGER_PARAMETER(availableParameters[0]))}
          >
            <MdAddCircleOutline /> Add parameter
          </Button>
        </Col>
      </Row>
    </>
  );
};

import { Col, Form, Row } from 'react-bootstrap';
import { SET_BRANCH } from '../../../../redux/slices/webhook';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Branches = () => {
  const dispatch = useDispatch();
  const branch = useAppSelector(state => state.webhook.branch);
  const branches = useAppSelector(state => state.jobs.branches.data, shallowEqual);
  return (
    <Row>
      <Col md={4}>
        <Form.Label style={{ paddingTop: 7 }}>Branch</Form.Label>
      </Col>
      <Col md={8}>
        <Form.Select
          onChange={e => dispatch(SET_BRANCH((e.target as HTMLSelectElement).value))}
          value={branch}
        >
          <option value="" disabled>
            Select branch&hellip;
          </option>
          {branches.map(b => (
            <option key={b} value={b}>
              {b}
            </option>
          ))}
        </Form.Select>
      </Col>
    </Row>
  );
};

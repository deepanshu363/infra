import { Add } from './Add';
import { Col, Form, Row } from 'react-bootstrap';
import { Delete } from './Delete';
import { Description } from './Description';
import { Parameter } from './Parameter';
import { Replace } from './Replace';
import { shallowEqual } from 'react-redux';
import { Spacer } from './Spacer';
import { useAppSelector } from '../../../../../hooks/useSelector';

export const Parameters = () => {
  const selectedParameterNames = useAppSelector(
    state => state.webhook.parameters.map(p => p.name),
    shallowEqual,
  );
  return (
    <div>
      <Row>
        <Col md={4}>
          <Form.Label style={{ paddingTop: 7 }}>Parameters</Form.Label>
        </Col>
        <Col md={8}>
          <Add />
        </Col>
      </Row>
      {selectedParameterNames.map(name => (
        <Row key={name}>
          <Spacer />
          <Replace name={name} />
          <Parameter name={name} />
          <Delete name={name} />
          <Description name={name} />
        </Row>
      ))}
      <Row>
        <Spacer />
      </Row>
    </div>
  );
};

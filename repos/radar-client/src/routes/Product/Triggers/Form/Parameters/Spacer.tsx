import { Col, Row } from 'react-bootstrap';

/**
 * A spacer to vertically separate the parameter controls
 */
export const Spacer = () => (
  <Row>
    <Col xs={12} md={12}>
      <div className="border-bottom border-gray" style={{ marginBottom: 10, marginTop: 10 }}></div>
    </Col>
  </Row>
);

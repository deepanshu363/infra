import { Col, Row } from 'react-bootstrap';
import { ReactNode } from 'react';
import { useAppSelector } from '../../../hooks/useSelector';

type WithNameProps = {
  name: string;
  children: ReactNode;
};

/**
 * Wraps a parameter control with the parameter name and description
 *
 * @param props The component props
 * @param props.name The parameter name
 * @param props.children The parameter control to wrap
 */
export const WithName = ({ name, children }: WithNameProps) => {
  const description = useAppSelector(
    state => state.jobs.parameters.data.find(p => p.name === name)?.description || '',
  );
  return (
    <Row style={{ marginBottom: 15 }}>
      <Col md={4}>
        <label htmlFor={`parameter-${name}`}>{name}</label>
      </Col>
      <Col md={8}>{children}</Col>
      <Col md={{ span: 8, offset: 4 }}>
        <small>{description}</small>
      </Col>
    </Row>
  );
};

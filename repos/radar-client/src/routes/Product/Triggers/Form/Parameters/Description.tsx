import { Col, Row } from 'react-bootstrap';
import { NameProps } from '../../../../../types/types';
import { useAppSelector } from '../../../../../hooks/useSelector';

/**
 * Displays the description for a parameter, if it is available
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const Description = ({ name }: NameProps) => {
  const description = useAppSelector(
    state => state.jobs.parameters.data.find(p => p.name === name)?.description,
  );
  if (!description) {
    return null;
  }
  return (
    <Row>
      <Col md={{ span: 8, offset: 4 }}>
        <small>{description}</small>
      </Col>
    </Row>
  );
};

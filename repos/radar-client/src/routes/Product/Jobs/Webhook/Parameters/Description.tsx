import { Col } from 'react-bootstrap';
import { NameProps } from '../../../../../types/types';
import { useAppSelector } from '../../../../../hooks/useSelector';

export const Description = ({ name }: NameProps) => {
  const description = useAppSelector(
    state => state.webhook.parameters.find(p => p.name === name)?.description || '',
  );
  if (!description) {
    return null;
  }
  return (
    <Col md={{ span: 8, offset: 4 }}>
      <small>{description}</small>
    </Col>
  );
};

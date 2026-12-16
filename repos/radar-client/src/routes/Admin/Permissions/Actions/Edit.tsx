import { Badge } from 'react-bootstrap';
import { WithGroupProps } from './types';

export const Edit = ({ group }: WithGroupProps) => {
  return (
    <div>
      {group.name}{' '}
      {group.restricted ? (
        <Badge bg="danger" style={{ verticalAlign: 2, fontSize: 10 }}>
          restricted
        </Badge>
      ) : null}
    </div>
  );
};

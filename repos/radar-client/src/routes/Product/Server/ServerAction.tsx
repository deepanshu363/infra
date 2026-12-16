import { Col } from 'react-bootstrap';
import { ReactNode } from 'react';

type ServerActionProps = {
  help: string;
  children: ReactNode;
};

/**
 * Wrapper for server action buttons
 *
 * @param props The component props
 * @param props.help A description for what the action does
 * @param props.children The wrapped components
 */
export const ServerAction = ({ help, children }: ServerActionProps) => {
  return (
    <Col
      lg={3}
      md={6}
      style={{
        display: 'flex',
        justifyContent: 'space-between',
        flexDirection: 'column',
        flexGrow: 1,
      }}
    >
      <p>
        <small>{help}</small>
      </p>
      {children}
    </Col>
  );
};

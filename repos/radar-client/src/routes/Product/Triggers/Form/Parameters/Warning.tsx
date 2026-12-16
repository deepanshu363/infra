import { Col, Row } from 'react-bootstrap';
import { Message } from '../../../../Common/Message';
import { NameProps } from '../../../../../types/types';
import { useAppSelector } from '../../../../../hooks/useSelector';

/**
 * Displays a warning when a parameter is part of the trigger definition,
 * but does not exists in the build system job.
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const Warning = ({ name }: NameProps) => {
  const exists = useAppSelector(state =>
    Boolean(state.jobs.parameters.data.find(p => p.name === name)),
  );
  if (exists) {
    // No need to display warning if the parameter exists
    return null;
  }
  return (
    <Row>
      <Col xs={12} md={{ span: 8, offset: 4 }}>
        <Message variant="warning" style={{ margin: 0, lineHeight: 1.2 }}>
          <small>
            This parameter is currently part of the trigger definition, but it does not exists in
            the build system job. Removing it would prevent it from being added back.
          </small>
        </Message>
      </Col>
    </Row>
  );
};

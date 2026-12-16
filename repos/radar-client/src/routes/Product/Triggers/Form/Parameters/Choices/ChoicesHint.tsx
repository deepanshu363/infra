import { Col, Row } from 'react-bootstrap';
import { Choices } from './Choices';
import { Message } from '../../../../../Common/Message';
import { NameProps } from '../../../../../../types/types';
import { selectParameterChoices } from '../../../../../../redux/slices/triggers/helpers';
import { useAppSelector } from '../../../../../../hooks/useSelector';

/**
 * For parameters have choices, displays a hint with the available choices
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const ChoicesHint = ({ name }: NameProps) => {
  const haveChoices = useAppSelector(state => selectParameterChoices(name)(state).length > 0);
  if (!haveChoices) {
    return null;
  } else {
    return (
      <Row>
        <Col xs={12} md={{ span: 8, offset: 4 }}>
          <Message variant="info" style={{ lineHeight: 1.2, margin: 0 }}>
            <small>
              This parameter allows the following choices: <Choices name={name} />, but any other
              value can also be used.
            </small>
          </Message>
        </Col>
      </Row>
    );
  }
};

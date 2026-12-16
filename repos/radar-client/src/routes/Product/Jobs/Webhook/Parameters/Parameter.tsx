import { BooleanControl } from './BooleanControl';
import { ChoiceControl } from './ChoiceControl';
import { Col } from 'react-bootstrap';
import { StringControl } from './StringControl';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { NameProps } from '../../../../../types/types';

export const Parameter = ({ name }: NameProps) => {
  const parameter = useAppSelector(state => state.webhook.parameters.find(p => p.name === name))!;
  if (parameter.type === 'BooleanParameterDefinition') {
    return (
      <Col md={6} xs={10}>
        <BooleanControl parameter={parameter} />
      </Col>
    );
  } else if (parameter.type === 'ChoiceParameterDefinition') {
    return (
      <Col md={6} xs={10}>
        <ChoiceControl parameter={parameter} />
      </Col>
    );
  } else {
    return (
      <Col md={6} xs={10}>
        <StringControl parameter={parameter} />
      </Col>
    );
  }
};

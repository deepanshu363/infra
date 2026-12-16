import { ChoicesHint } from './Choices/ChoicesHint';
import { Delete } from './Delete';
import { Description } from './Description';
import { Fragment, memo } from 'react';
import { NameProps } from '../../../../../types/types';
import { ParameterValue } from './ParameterValue';
import { Replace } from './Replace';
import { Row } from 'react-bootstrap';
import { Warning } from './Warning';

/**
 * Top level structure for displaying a parameter
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const Parameter = memo(({ name }: NameProps) => (
  <Fragment key={name}>
    <Row>
      <Replace name={name} />
      <ParameterValue name={name} />
      <Delete name={name} />
    </Row>
    <Description name={name} />
    <Warning name={name} />
    <ChoicesHint name={name} />
  </Fragment>
));

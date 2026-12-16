import { Col } from 'react-bootstrap';
import { NameProps } from '../../../../../types/types';
import { ParameterControl } from './ParameterControl';
import { ParameterHighlight } from './ParameterHighlight';

/**
 * This is wrapper for displaying the `input` control
 * used to edit the value of a parameter.
 *
 * The control highlights the dynamically configured parameters
 * as they are typed. This component layers an editable div
 * control in the foreground with a black caret and transparent
 * text. The background layer displays the parsed parameter
 * with the dynamically configured parameters highlighted.
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const ParameterValue = ({ name }: NameProps) => {
  return (
    <Col xs={10} md={6}>
      <div style={{ position: 'relative' }}>
        <ParameterHighlight name={name} />
        <ParameterControl name={name} />
      </div>
    </Col>
  );
};

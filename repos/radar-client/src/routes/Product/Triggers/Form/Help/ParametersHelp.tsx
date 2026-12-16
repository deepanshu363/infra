import { DynamicValues } from './DynamicValues';
import { Highlighted } from '../Parameters/Highlighted';

/**
 * Help content shown in the target job parameters section of the edit trigger form
 */
export const ParametersHelp = () => (
  <div>
    <p>
      <strong>Job Parameters</strong>
    </p>
    <p>Optionally, define any parameters to be passed to the target job.</p>
    <p>
      Parameter values can be string literals, dynamic values that are resolved at runtime or a mix
      of both.
    </p>
    <p>
      Dynamic values are delimited by the <code>%</code> character and can be placed anywhere in the
      parameter value. Valid dynamic values are listed below and are{' '}
      <Highlighted>highlighted</Highlighted> in the text inputs.
    </p>
    <p>
      <DynamicValues />
    </p>
  </div>
);

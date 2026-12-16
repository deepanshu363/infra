import { arrayEqualByFunc } from '../../../../../utilities/comparators';
import { Highlighted } from './Highlighted';
import { NameProps } from '../../../../../types/types';
import { useAppSelector } from '../../../../../hooks/useSelector';

/**
 * Displays a non selectable control styled like an input
 * with the parsed and highlighted parameter value.
 * @see `ParameterValue.tsx`
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const ParameterHighlight = ({ name }: NameProps) => {
  const parsed = useAppSelector(
    state => state.triggers.parsedParameters.find(p => p.Key === name)?.Value ?? [],
    arrayEqualByFunc(part => part.type + part.value),
  );
  return (
    <div
      style={{
        position: 'absolute',
        top: 0,
        right: 0,
        bottom: 0,
        left: 0,
        userSelect: 'none',
        overflowWrap: 'break-word',
        height: 'unset',
      }}
      className="form-control"
    >
      {parsed.map((parameter, index) => {
        if (parameter.type === 'literal') {
          return parameter.value;
        } else {
          return <Highlighted key={index}>%{parameter.value}%</Highlighted>;
        }
      })}
    </div>
  );
};

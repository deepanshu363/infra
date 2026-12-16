import { CheckboxControl, CheckboxOption } from './CheckboxControl';
import { ControlHelp, WithLabel } from './WithLabel';

export type CheckboxesControlProps = {
  name: string;
  help?: ControlHelp;
  options: CheckboxOption[];
};

/**
 * A checkboxes form control
 *
 * @param props The component props
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.options A list of options, each containing a label,
 *                      a redux selector and an action creator
 */
export const CheckboxesControl = ({ name, help, options }: CheckboxesControlProps) => {
  return (
    <WithLabel name={name} help={help}>
      <div style={{ display: 'flex', justifyContent: 'flex-start', position: 'relative' }}>
        {options.map(option => (
          <CheckboxControl
            key={option.label}
            label={option.label}
            set={option.set}
            selector={option.selector}
            help={option.help}
          />
        ))}
      </div>
    </WithLabel>
  );
};

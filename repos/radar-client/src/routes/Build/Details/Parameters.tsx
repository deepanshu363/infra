import { DumbTable } from '../../Common/DumbTable/DumbTable';
import { LongValue } from '../Common/LongValue';
import { Parameter } from '../../../redux/slices/build/types';
import { Section } from '../Common/Section';

export const Parameters = () => (
  <Section title="Parameters">
    <DumbTable<Parameter>
      item="parameters"
      data={state => state.build.parameters.data}
      fetching={state => state.build.parameters.fetching}
      error={state => state.build.parameters.error}
      marginBottom={0}
      columns={[
        { name: 'Name', selector: row => row.Name },
        {
          name: 'Value',
          selector: row => <LongValue title={row.Name + ' parameter'}>{row.Value}</LongValue>,
        },
      ]}
    />
  </Section>
);

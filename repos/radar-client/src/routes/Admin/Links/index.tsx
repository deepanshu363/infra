import { ConfigurationValue } from '../../../redux/slices/configuration/types';
import { ExternalLink } from '../../Utility/ExternalLink';
import { FETCH_BUILD_CONFIGURATION_VALUES } from '../../../redux/slices/configuration';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';

export const Links = () => (
  <MemoryTable<ConfigurationValue>
    id="links"
    columns={builder =>
      builder.STRING({ field: 'Description' }).STRING({
        field: 'Value',
        human: 'Url',
        render: row => <ExternalLink icon href={row.Value} />,
      })
    }
    help={false}
    fetch={FETCH_BUILD_CONFIGURATION_VALUES()}
    selectors={{
      data: state =>
        state.buildConfiguration.values.filter(value => value.Groups.indexOf('ADMIN_LINKS') >= 0),
      error: state => state.buildConfiguration.fetchingValuesErrorResponse,
      fetching: state => state.buildConfiguration.fetchingValues,
    }}
  />
);

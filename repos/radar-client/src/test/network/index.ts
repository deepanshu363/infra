import { build } from './build';
import { buildNow } from './buildNow';
import { builds } from './builds';
import { configuration } from './configuration';
import { docker } from './docker';
import { jobs } from './jobs';
import { launchpad } from './launchpad';
import { navigation } from './navigation';
import { notifications } from './notifications';
import { permissions } from './permissions';
import { products } from './products';
import { servers } from './servers';
import { signing } from './signing';
import { triggers } from './triggers';
import { user } from './user';
import { vault } from './vault';

export const handlers = [
  ...build,
  ...buildNow,
  ...builds,
  ...configuration,
  ...docker,
  ...jobs,
  ...launchpad,
  ...navigation,
  ...notifications,
  ...permissions,
  ...products,
  ...servers,
  ...signing,
  ...triggers,
  ...user,
  ...vault,
];

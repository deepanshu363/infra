from .payload import options
from .radar import createJobsForProduct

def configureJobs():
  """Configures jobs associated with a product
  and sets them up in radar
  """
  if options.skip_jobs:
    print('Skipping jobs creation...')
    return
  if options.product_id is None:
    print('No product to configure jobs...')
    return
  print('Configuring jobs...')
  response = createJobsForProduct()
  print('Jenkins returned status {}'.format(response))

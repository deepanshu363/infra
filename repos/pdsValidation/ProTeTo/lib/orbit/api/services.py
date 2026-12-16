__copyright__ = "Copyright 2020, McAfee"
__author__ = "Munichandra_Yadam@McAfee.com, deepanshu.aggarwal@trellix.com"

import os
from time import sleep
from jenkinsapi.jenkins import Jenkins
from utils.logger import Log


class OrbitApi:
    """Class representing the Orbit Api for Jenkins operations."""

    def __init__(self, username, password, productname, environment="Staging", url=None):
        """Initialize OrbitApi with authentication and server details."""
        Log.info("-- OrbitApi() --")
        
        self.username = username
        self.password = password
        self.productname = productname
        
        # Configure base URL
        os.environ.setdefault("PYTHONHTTPSVERIFY", "0")
        if url is not None:
            self.__url = url
        elif environment.lower() == 'staging':
            self.__url = "https://jenkins-staging.orbit.corp.entsec.com"
        else:
            self.__url = "https://jenkins.orbit.corp.entsec.com"
            
        self.__url = f"{self.__url}/product/{productname}"
        Log.info(f"Jenkins URL: {self.__url}")
        
        # Initialize server
        self._initialize_server()

    def _initialize_server(self):
        """Initialize or reinitialize Jenkins server connection."""
        try:
            self.server = Jenkins(
                self.__url,
                username=self.username,
                password=self.password,
                timeout=90
            )
            Log.info("Jenkins server connection initialized successfully")
        except Exception as e:
            Log.error(f"Failed to initialize Jenkins server: {str(e)}")
            raise

    def _retry_with_new_crumb(self, func, *args, max_retries=3, retry_delay=5, **kwargs):
        """Execute a function with automatic crumb refresh on failure."""
        last_exception = None
        
        for attempt in range(max_retries):
            try:
                return func(*args, **kwargs)
            except Exception as e:
                last_exception = e
                if attempt < max_retries - 1:
                    Log.error(f"Operation failed (attempt {attempt + 1}/{max_retries}): {str(e)}")
                    sleep(retry_delay)
                    self._initialize_server()
                else:
                    break
                    
        Log.error(f"Operation failed after {max_retries} attempts: {str(last_exception)}")
        raise last_exception

    def trigger_jenkins_job(self, job_name, params_dict=None, wait=False):
        """Trigger a Jenkins job with comprehensive error handling."""
        Log.info(f"Triggering Jenkins job: {job_name}")
        
        def _trigger_and_wait():
            try:
                job = self.server[job_name]
            except Exception as e:
                Log.error(f"Error accessing job {job_name}, reinitializing: {str(e)}")
                self._initialize_server()
                job = self.server[job_name]

            # Handle parameters
            if params_dict is None:
                try:
                    job_params = self.get_job_default_params(job_name)
                    Log.info(f"Using default parameters for {job_name}: {job_params}")
                except Exception as e:
                    Log.error(f"Failed to get default parameters: {str(e)}")
                    job_params = {}
            else:
                job_params = params_dict

            # Trigger build
            queue_item = job.invoke(build_params=job_params)
            Log.info(f"Job {job_name} queued successfully")

            if wait:
                try:
                    Log.info(f"Waiting for {job_name} to start...")
                    build = self._wait_for_queue_item(queue_item)
                    
                    if not build:
                        Log.error(f"Build failed to start for {job_name}")
                        return "FAILURE"
                    
                    Log.info(f"Job {job_name} started building")
                    build.block_until_complete()
                    
                    build_number = queue_item.get_build_number()
                    if not build_number:
                        Log.error("Failed to get build number")
                        return "FAILURE"
                        
                    build = job.get_build(build_number)
                    status = build.get_status()
                    
                    Log.info(f"Job {job_name} completed with status: {status}")
                    return status if status else "FAILURE"
                except Exception as e:
                    Log.error(f"Error during build execution: {str(e)}")
                    return "FAILURE"
                    
            return "SUCCESS"

        try:
            return self._retry_with_new_crumb(_trigger_and_wait)
        except Exception as e:
            Log.error(f"Failed to trigger {job_name}: {str(e)}")
            return "FAILURE"

    def get_job_default_params(self, job_name):
        """Get default parameters for a Jenkins job."""
        def _get_params():
            job = self.server[job_name]
            if job.has_params():
                params = job.get_params()
                return {
                    param['name']: param.get('defaultParameterValue', {}).get('value', '')
                    for param in params
                    if 'name' in param
                }
            return {}
            
        return self._retry_with_new_crumb(_get_params)

    def _wait_for_queue_item(self, queue_item, max_retries=15, delay=10):
        """Wait for a queued item with enhanced retry logic."""
        for attempt in range(max_retries):
            try:
                result = queue_item.block_until_building()
                if result:
                    return result
                Log.error(f"Build not started after attempt {attempt + 1}")
                if attempt < max_retries - 1:
                    sleep(delay)
            except Exception as e:
                if attempt < max_retries - 1:
                    Log.error(f"Wait attempt {attempt + 1} failed: {str(e)}")
                    sleep(delay)
                else:
                    Log.error("Max wait attempts reached")
                    return None
        return None

    def get_build_number(self, job_name):
        """Get latest and last completed build numbers for a job."""
        Log.info("-- get_build_number() --")
        try:
            job = self.server.get_job(job_name)
            latest_build_number = job.get_last_buildnumber()
            last_completed_build_number = job.get_last_completed_buildnumber()
            return latest_build_number, last_completed_build_number
        except Exception as e:
            Log.error(f"Error getting build numbers: {str(e)}")
            return None, None

    def get_jenkins_job_console(self, job_name, build_number):
        """Get console output for a specific build."""
        Log.info(f"Getting console output for {job_name} #{build_number}")
        
        def _get_console():
            job = self.server.get_job(job_name)
            build = job.get_build(build_number)
            return build.get_console()
            
        return self._retry_with_new_crumb(_get_console)

    def stop_build(self, job_name, build_number):
        """Stop a running build."""
        Log.info(f"Attempting to stop build {job_name} #{build_number}")
        
        def _stop():
            job = self.server.get_job(job_name)
            build = job.get_build(build_number)
            if build.is_running():
                build.stop()
                Log.info(f"Successfully stopped build {build_number} of {job_name}")
            else:
                Log.info(f"Build {build_number} of {job_name} is not currently running")
                
        self._retry_with_new_crumb(_stop)

    def get_next_build_number(self, job_name):
        """Get the next build number for a job."""
        Log.info(f"Getting next build number for {job_name}")
        
        def _get_next():
            job = self.server.get_job(job_name)
            return job.get_next_build_number()
            
        return self._retry_with_new_crumb(_get_next)
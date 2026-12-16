import groovy.json.JsonSlurper
import hudson.model.Action
import hudson.model.Cause.UserIdCause
import hudson.model.CauseAction
import hudson.model.ParametersAction
import hudson.model.User

// We used to just POST to the job URL directly, but that would assign
// the service account as the creator of the build and management want
// to always see the id of the actual user in Radar, even when a service
// account performs the action on their behalf.

// Decode the JSON encoded payload for the script
def payload = new JsonSlurper().parseText('''%PAYLOAD%''')
// This lookup with the second parameter as `true`
// creates the user if it doesn't exist.
User.getById(payload.username, true)
// If we didn't make sure that the user exists above and
// passed an non-existent user id here, the build would
// be attributed to user "anonymous".
def cause = new UserIdCause(payload.username)
// Find the job to schedule a build for.
// Traverse one item at a time to make sure that
// any slashes in the item names are correctly handled.
def job = payload.job.inject(Jenkins.instance, { prev, next -> prev?.getItem(next) })
if (job == Jenkins.instance) {
    // Can't find the job
    println(false)
} else {
    // Get the parameter definitions from the job
    def definitions = job.getProperty(
        'hudson.model.ParametersDefinitionProperty'
    )?.parameterDefinitions
    // Convert the parameters from Map<string, string>
    ParameterValue[] parameters = payload.parameters.collect { key, value ->
        definitions?.find { it.name == key }?.createValue(value)
    }
    .findAll { it != null }
    // Merge the parameter and user id actions
    Action[] actions = [
        new CauseAction(cause),
        new ParametersAction(parameters),
    ]
    // Kick off the build with a 1 second quiet period
    def result = job.scheduleBuild2(1, actions)
    // `true` if the build was scheduled, `false` if there was an error
    println(result != null)
}

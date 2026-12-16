import org.codehaus.groovy.tools.groovydoc.antlr4.*
import org.codehaus.groovy.tools.groovydoc.*
import org.codehaus.groovy.runtime.*
import java.time.*

/**
 * This program is used as a replacement for the default `groovydoc` tool.
 * It is integrated into the `groovydoc`'s Java API and implements a subset
 * of the output using conventions that are specific to this project.
 */

/**
 * Escape the most important html entities.
 */
def escapeHtmlEntities(def input) {
    return input.replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
}

def parseAnnotationDescription(def annotation) {
    def description = annotation.description()
    if (annotation.name == 'Deprecated') {
        if (description) {
            def alternatives = description.substring(9, description.length() - 2).split(',')
            return 'Please use one of the below alternatives.<ul><li><code>' + alternatives.join('</code></li><li><code>') + '</code></li></ul>'
        } else {
            return 'There are no available alternatives.'
        }
    }
    return ''
}

/**
 * Parses the doc comments for one method into a HashMap.
 */
def parseMethod(def file, def method) {
    def name = method.name()
    if (name == 'call') {
        name = file.name
    } else {
        name = file.name + '.' + name
    }
    def params = method.parameters.collect {
        type = it.typeName()
        if (type == 'java/lang/Object' || type == 'Object') {
            type = 'def'
        }
        type + ' ' +  it.name()
    }.join(', ')
    def returns = method.returnType().typeName()
    if (returns == 'java/lang/Object' || returns == 'Object') {
        returns = 'def'
    }
    def signature = returns + ' ' + name + '(' + params + ')'
    def id = signature.replaceAll('\\s+', '_')
    return [
        id: escapeHtmlEntities(id),
        signature: escapeHtmlEntities(signature),
        annotations: method.annotations().collect {
            [
                name: it.name(),
                description: parseAnnotationDescription(it),
            ]
        },
        comment: method.commentText().replaceAll(
            '\\[OPTIONAL\\]',
            ' <span class="optional">optional</span> '
        ).replaceAll(
            '\\[T:(.*?)\\]',
            ' <span class="type">$1</span> '
        ).replaceAll(
            '\\[DEFAULT:(.*?)\\]',
            ' Defaults to <code>$1</code>. '
        ).replaceAll(
            '(?is)<pre>[\\n\\s]*',
            '<pre><code class="language-groovy"> '
        ).replaceAll(
            '(?is)[\\n\\s]*</pre>',
            '</code></pre>'
        ).replaceAll(
            '(https?://.*?)([\\n\\s<])',
            '<a target="_blank" href="$1">$1</a>$2'
        ),
    ]
}

/**
 * Parses the doc comments for a list of files into a list.
 */
def parseFiles(def list) {
    def parser = new GroovyDocParser([], new Properties());
    def files = []
    list.sort()
    for (def file in list) {
        def src = ResourceGroovyMethods.getText(file)
        def parsed = parser.getClassDocsFromSingleSource(
            "pipeline-common",
            file.name,
            src
        )
        files += [
            // removed `.groovy` extension
            name: file.name.substring(0, file.name.length() - 7),
            parsed: parsed,
        ]
    }

    // get all the methods that match our criteria
    for (def file in files) {
        for (def c in file.parsed) {
            def methods = c.value.methods().findAll {
                // the criteria is public not default methods
                it.public && it.name() != 'main' && it.name() != 'run'
            }
            if (methods) {
                file.methods = methods.sort { a, b ->
                    if (a.name() == 'call') {
                        return -1
                    } else if (b.name() == 'call') {
                        return 1
                    } else {
                        return a.name() <=> b.name()
                    }
                }
            }
        }
    }
    // remove all files that don't have any methods that match our criteria
    files = files.findAll { it.methods }
    files.each { file ->
        file.methods = file.methods.collect { method ->
            parseMethod(file, method)
        }
    }
    return files
}

// Get the orbitbuild class
def classes = parseFiles([new File('src/org/mcafee/orbitbuild.groovy')])
// Get all the globals from "./vars"
def globals = parseFiles(new File('vars').listFiles())

def engine = new groovy.text.SimpleTemplateEngine()

def tocTemplate = new File('.orbit/assets/toc.html').text
def toc = ''
toc += engine.createTemplate(tocTemplate).make([ section: "Classes", files: classes ])
toc += engine.createTemplate(tocTemplate).make([ section: "Globals", files: globals ])

def contentTemplate = new File('.orbit/assets/content.html').text
def content = ''
content += engine.createTemplate(contentTemplate).make([ section: "Classes", files: classes ])
content += engine.createTemplate(contentTemplate).make([ section: "Globals", files: globals ])

def template = new File('.orbit/assets/root.html').text
println engine.createTemplate(template).make([
    toc: toc,
    content: content,
    now: Instant.now(),
])

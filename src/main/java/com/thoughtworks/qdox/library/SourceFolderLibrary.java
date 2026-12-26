package com.thoughtworks.qdox.library;

/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.net.MalformedURLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

import com.thoughtworks.qdox.model.JavaClass;
import com.thoughtworks.qdox.model.JavaModule;
import com.thoughtworks.qdox.model.JavaPackage;
import com.thoughtworks.qdox.model.JavaSource;
import com.thoughtworks.qdox.model.impl.DefaultJavaPackage;

/**
 * 
 * @author Robert Scholte
 * @since 2.0
 */
public class SourceFolderLibrary
    extends SourceLibrary
{
    private List<File> sourceFolders = new LinkedList<File>();

    public SourceFolderLibrary( AbstractClassLibrary parent  )
    {
        super( parent );
    }

    public SourceFolderLibrary( AbstractClassLibrary parent, File sourceFolder )
    {
        super( parent );
        this.sourceFolders.add( sourceFolder );
    }

    public JavaModule addSourceFolder( File sourceFolder )
    {
        this.sourceFolders.add( sourceFolder );
        return resolveJavaModule( sourceFolder );
    }

    @Override
    public Collection<JavaModule> getJavaModules()
    {
        return resolveJavaModules();
    }
    
    private Collection<JavaModule> resolveJavaModules()
    {
        Collection<JavaModule> modules = new ArrayList<JavaModule>(sourceFolders.size());
        for ( File sourceFolder : sourceFolders )
        {
            JavaModule module = resolveJavaModule( sourceFolder );
            if( module != null)
            {
                modules.add( module );
            }
        }
        return modules;
    }
    
    private JavaModule resolveJavaModule( File sourceFolder )
    {
        JavaModule result = null;
        File moduleInfoFile = new File( sourceFolder, "module-info.java" );
        if ( moduleInfoFile.isFile()  )
        {
            try
            {
                result = parse( new FileReader( moduleInfoFile ), moduleInfoFile.toURI().toURL() ).getModuleInfo();
            }
            catch ( FileNotFoundException e )
            {
                // noop
            }
            catch ( MalformedURLException e )
            {
               // noop
            }
        }
        return result;
    }

    @Override
    protected JavaPackage resolveJavaPackage( String packageName )
    {
        JavaPackage result = super.resolveJavaPackage( packageName );
        if ( result == null && packageName != null )
        {
            result = resolveJavaPackageFromSourceFolders( packageName );
        }
        return result;
    }

    private JavaPackage resolveJavaPackageFromSourceFolders( String packageName )
    {
        DefaultJavaPackage result = null;
        Set<String> registeredClassNames = new HashSet<String>();
        for ( File sourceFolder : sourceFolders )
        {
            File packageFolder = new File( sourceFolder, packageName.replace( '.', File.separatorChar ) );
            if ( !packageFolder.isDirectory() )
            {
                continue;
            }
            File[] sourceFiles = packageFolder.listFiles();
            if ( sourceFiles == null )
            {
                continue;
            }
            for ( File sourceFile : sourceFiles )
            {
                if ( !sourceFile.isFile() || !sourceFile.getName().endsWith( ".java" )
                    || "package-info.java".equals( sourceFile.getName() )
                    || "module-info.java".equals( sourceFile.getName() ) )
                {
                    continue;
                }
                try
                {
                    JavaSource source = parse( new FileReader( sourceFile ), sourceFile.toURI().toURL() ).getSource();
                    if ( source == null )
                    {
                        continue;
                    }
                    for ( JavaClass javaClass : source.getClasses() )
                    {
                        if ( packageName.equals( javaClass.getPackageName() ) )
                        {
                            if ( result == null )
                            {
                                result = new DefaultJavaPackage( packageName );
                                result.setClassLibrary( this );
                            }
                            addClass( result, javaClass, registeredClassNames );
                        }
                    }
                }
                catch ( FileNotFoundException e )
                {
                    // noop
                }
                catch ( MalformedURLException e )
                {
                    // noop
                }
            }
        }
        return result;
    }

    private void addClass( DefaultJavaPackage javaPackage, JavaClass javaClass, Set<String> registeredClassNames )
    {
        if ( registeredClassNames.add( javaClass.getFullyQualifiedName() ) )
        {
            javaPackage.addClass( javaClass );
        }
        for ( JavaClass nestedClass : javaClass.getNestedClasses() )
        {
            addClass( javaPackage, nestedClass, registeredClassNames );
        }
    }

    @Override
    protected JavaClass resolveJavaClass( String className )
    {
        JavaClass result = super.resolveJavaClass( className );
        String mainClassName = className.split( "\\$" )[0];
        File sourceFile = getSourceFile( mainClassName );
        if ( sourceFile != null )
        {
            result = getClassFromSourceFile( sourceFile, className );
        }
        return result;
    }
    
    /**
     * Loops over the sourceFolder to find a classReference.
     * It will try to map the className to a file.
     * 
     */
    @Override
    protected boolean containsClassReference( String className )
    {
        boolean result = super.containsClassReference( className );
        if ( !result )
        {
            String mainClassName = className.split( "\\$" )[0];
            File sourceFile = getSourceFile( mainClassName );
            if ( sourceFile != null )
            {
                if ( mainClassName.equals( className ) ) {
                    result = true;
                } else {
                    result = getClassFromSourceFile( sourceFile, className ) != null;
                }
            }
        }
        return result;
    }

    private File getSourceFile( String mainClassName )
    {
        for ( File sourceFolder : sourceFolders )
        {
            File classFile = new File( sourceFolder, mainClassName.replace( '.', File.separatorChar ) + ".java" );
            if ( classFile.isFile() )
            {
                return classFile;
            }
        }
        return null;
    }

    private JavaClass getClassFromSourceFile( File sourceFile, String className )
    {
        try
        {
            JavaSource source = parse( new FileReader( sourceFile ), sourceFile.toURI().toURL() ).getSource();
            return source.getClassByName( className );
        }
        catch ( FileNotFoundException e )
        {
        }
        catch ( MalformedURLException e )
        {
        }
        return null;
    }
}

pipeline {
    agent any

    tools {
        maven 'Maven'
        jdk 'JDK17'
    }

    environment {
        S3_BUCKET  = 'liveinlink-test-reports'
        AWS_REGION = 'ap-south-1'
    }

    parameters {
        choice(
            name: 'ENVIRONMENT',
            choices: ['local', 'staging', 'prod'],
            description: 'Environment to run tests against'
        )
        string(
            name: 'BASE_URL',
            defaultValue: 'http://localhost:8081/api',
            description: 'Backend API base URL'
        )
        string(
            name: 'AUTH_TOKEN',
            defaultValue: '',
            description: 'JWT token for authenticated tests'
        )
    }

    stages {

        stage('Checkout') {
            steps {
                git branch: 'main',
                    url: 'https://github.com/liveinlinkofficial-dev/liveinlink-api-tests.git'
            }
        }

        stage('Update Config') {
            steps {
                sh """
                    sed -i '' 's|BASE_URL=.*|BASE_URL=${params.BASE_URL}|' src/test/resources/config.properties
                    sed -i '' 's|ENVIRONMENT=.*|ENVIRONMENT=${params.ENVIRONMENT}|' src/test/resources/config.properties
                    sed -i '' 's|AUTH_TOKEN=.*|AUTH_TOKEN=${params.AUTH_TOKEN}|' src/test/resources/config.properties
                """
            }
        }

        stage('Build') {
            steps {
                sh 'mvn clean compile -DskipTests'
            }
        }

        stage('Run API Tests') {
            steps {
                sh 'mvn test -DsuiteXmlFile=testng-api.xml'
            }
            post {
                always {
                    testNG(
                        reportFilenamePattern: '**/target/surefire-reports/testng-results.xml'
                    )
                }
            }
        }

        stage('Publish Report') {
            steps {
                publishHTML(target: [
                    allowMissing         : false,
                    alwaysLinkToLastBuild: true,
                    keepAll              : true,
                    reportDir            : 'reports',
                    reportFiles          : '*.html',
                    reportName           : 'API Extent Test Report'
                ])
            }
        }

        stage('Upload Report to S3') {
            steps {
                withAWS(credentials: 'aws-credentials', region: "${AWS_REGION}") {
                    s3Upload(
                        bucket             : "${S3_BUCKET}",
                        includePathPattern : 'reports/*.html',
                        workingDir         : '.'
                    )
                }
            }
        }

        stage('Notify') {
            steps {
                echo "✅ API Tests complete | Env: ${params.ENVIRONMENT} | URL: ${params.BASE_URL}"
                echo "📊 Report uploaded to s3://${S3_BUCKET}/reports/"
            }
        }
    }

    post {
        success {
            echo '✅ All API tests passed'
        }
        failure {
            echo '❌ API tests failed — check Extent report in S3'
        }
        always {
            cleanWs()
        }
    }
}
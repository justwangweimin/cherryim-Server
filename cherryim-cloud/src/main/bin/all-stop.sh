#!/bin/bash

/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-gateway.sh stop
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-oauth.sh stop
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-base.sh stop
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-system.sh stop
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-ai.sh stop
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-im.sh stop
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-ws.sh stop